package com.zack.push.server.protocol;

/**
 * 统一推送二进制协议帧，所有协议字段长度常量统一收口在此。
 *
 * <pre>
 * ========================== 公共帧头 (10 字节, 大端) ==========================
 * +---------------+-------------+----------+---------------------+------------+
 * | MAGIC (4B)    | VERSION(1B) | TYPE(1B) | BODY_LENGTH (4B)    | BODY (N B) |
 * | 0x50555348    | 0x01        | 见下表    | 0 ~ 65536           | 载荷内容    |
 * +---------------+-------------+----------+---------------------+------------+
 *
 * ============================ 各帧 Body 格式一览 ==============================
 * [0x1x 注册与会话]
 * 0x11 DEVICE_REGISTER (C -> S, 36B)
 *      install_uuid (36B ASCII)
 *
 * 0x12 DEVICE_REGISTER_RESULT (S -> C)
 *      成功 (38B): result_code (2B, 0) + device_id (36B ASCII)
 *      失败 (2B) : result_code (2B, 2001)
 *
 * 0x13 SESSION_OPEN (C -> S, 36B)
 *      device_id (36B ASCII)
 *
 * 0x14 SESSION_READY (S -> C, 0B)
 *      空载荷
 *
 * 0x15 SESSION_REJECTED (S -> C, 2B)
 *      result_code (2B, 1001=未注册 / 2001=服务端临时不可用)
 *
 * [0x2x 心跳保活]
 * 0x21 HEARTBEAT (C -> S, 0B)
 *      空载荷
 *
 * 0x22 HEARTBEAT_REPLY (S -> C, 0B)
 *      空载荷
 *
 * [0x3x 推送消息]
 * 0x31 PUSH_DELIVER (S -> C, >= 10B)
 *      msg_id (8B uint64) + pkg_len (2B uint16) + target_pkg (UTF-8, pkg_len B) + payload (UTF-8, 剩余字节)
 *
 * 0x32 PUSH_ACK (C -> S, 8B)
 *      msg_id (8B uint64)
 *
 * [0x4x 应用注册]
 * 0x41 APP_REGISTER (C -> S, > 38B)
 *      request_id (4B uint32) + app_key (32B ASCII) + pkg_len (2B uint16) + pkg (UTF-8, pkg_len B)
 *
 * 0x42 APP_REGISTER_RESULT (S -> C)
 *      成功 (38B): request_id (4B uint32) + result_code (2B, 0) + token (32B ASCII)
 *      失败 (6B) : request_id (4B uint32) + result_code (2B, 1002=应用校验失败 / 2001=临时不可用)
 * </pre>
 */
public record PushFrame(PushFrameType type, byte[] body) {
    public static final int MAGIC = 0x50555348; // PUSH
    public static final int VERSION = 1;
    public static final int HEADER_SIZE = 10;
    public static final int MAX_BODY_SIZE = 64 * 1024;

    public static final int INSTALL_UUID_SIZE = 36;
    public static final int DEVICE_ID_SIZE = 36;
    public static final int APP_KEY_SIZE = 32;
    public static final int TOKEN_SIZE = 32;
    public static final int REQUEST_ID_SIZE = 4;
    public static final int MSG_ID_SIZE = 8;
    public static final int RESULT_CODE_SIZE = 2;
    public static final int PKG_LEN_SIZE = 2;

    public static final byte[] EMPTY_BODY = new byte[0];
}
