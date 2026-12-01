# Push Server

## 设备注册进度

服务端已接好 `DEVICE_REGISTER` 的解码、分发、异步入库和结果编码。`pushd` 目前仍发送文本 `PING\n`，设备端还需要接入二进制注册帧的发送和结果解析。


## 建立 TCP 连接

[NettyServer](src/main/java/com/zack/push/server/netty/NettyServer.java) 启动时绑定 `push.netty.port`，当前配置为 `9000`。[ServerChannelInitializer](src/main/java/com/zack/push/server/netty/ServerChannelInitializer.java) 为每条新连接装配一次 pipeline。

```text
设备发起 TCP 连接
  → bossGroup 接受连接
  → 将子 Channel 注册到 workerGroup 的一个 EventLoop
  → ServerChannelInitializer.initChannel()
      按顺序挂载 PushFrameDecoder、PushFrameEncoder、DeviceSessionHandler
  → DeviceSessionHandler.channelActive()
      创建 DeviceSession，存入当前 Channel 的属性
```

`ServerChannelInitializer`、`PushFrameEncoder`、`DeviceSessionHandler`、`FrameProcessorDispatcher` 和 `DeviceRegisterProcessor` 在同一个 Spring 容器中共享。每条连接各自有一个 Decoder 和一个 `DeviceSession`。连接关闭时，`channelInactive()` 清理该 Channel 的会话。

## 处理 `DEVICE_REGISTER`

建连后，已经接管连接的 worker EventLoop 负责读取后续 TCP 字节。数据库任务完成后，`DeviceSession` 通过 `ctx.executor()` 把处理结果交回同一个 EventLoop。

```text
worker EventLoop
  → PushFrameDecoder 等齐整帧，产出 PushFrame(DEVICE_REGISTER, body)
  → DeviceSessionHandler.channelRead0() 取出当前连接的 DeviceSession
  → FrameProcessorDispatcher 按 PushFrameType 查到 DeviceRegisterProcessor
  → DeviceSession.tryBeginHandshake() 标记握手进行中
  → DeviceRegisterProcessor.process() 将 body 解析为 ASCII 字符串并校验设备 ID
      ↓ 提交入库任务
deviceDatabaseExecutor
  → DeviceService.registerDevice(deviceId)
  → DeviceMapper.insertIfAbsent(deviceId) 写入 MySQL 的 push_device
      ↓ 通过 ctx.executor() 返回原 EventLoop
worker EventLoop
  → DeviceSession.completeHandshakeWhen() 的回调检查连接和握手状态
  → DeviceSession.reply(DEVICE_REGISTER_RESULT)
  → PushFrameEncoder 编码响应并写回 TCP
```

由 [DeviceRegisterProcessor](src/main/java/com/zack/push/server/netty/dispatch/processor/DeviceRegisterProcessor.java) 将载荷转换为 `deviceId`，格式为小写十六进制的 `8-4-4-4-12` 字符串。连接在入库期间断开时，[DeviceSession](src/main/java/com/zack/push/server/netty/session/DeviceSession.java) 会跳过回包。`push_device.device_id` 应为主键或唯一键，同一个 ID 重复注册时，数据库保留已有记录，服务端仍返回成功。

## 注册帧格式

公共帧头共 6 字节，由 4 字节魔数 `50 55 53 48`（ASCII `PUSH`）、1 字节版本 `01` 和 1 字节类型组成。Decoder 通过 [PushFrameType](src/main/java/com/zack/push/server/protocol/PushFrameType.java) 查载荷长度。

| 帧 | 方向 | 类型 | 载荷 | 总长度 |
| --- | --- | --- | --- | --- |
| `DEVICE_REGISTER` | 设备 → 服务端 | `0x05` | 36 字节 ASCII 设备 ID | 42 字节 |
| `DEVICE_REGISTER_RESULT` | 服务端 → 设备 | `0x06` | 2 字节大端结果码 | 8 字节 |

结果码 `0` 表示设备记录已存在或成功写入，`2001` 表示入库任务被拒绝或执行失败。非法帧和握手状态冲突按协议错误关闭连接。

注册成功后，会话保持未上线。上线流程由 `SESSION_OPEN` 触发，对应处理器待接入。
