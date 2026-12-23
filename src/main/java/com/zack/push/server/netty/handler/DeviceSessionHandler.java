package com.zack.push.server.netty.handler;

import com.zack.push.server.netty.delivery.NettyPushDeliveryGateway;
import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.dispatch.FrameProcessorDispatcher;
import com.zack.push.server.netty.session.DeviceChannelHolder;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.service.PushMessageService;
import io.netty.channel.*;
import io.netty.handler.codec.CorruptedFrameException;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;


// 全局共享单例
@Component
@ChannelHandler.Sharable
public class DeviceSessionHandler extends SimpleChannelInboundHandler<PushFrame> {

    private static final Logger log = LoggerFactory.getLogger(DeviceSessionHandler.class);

    @Autowired
    private FrameProcessorDispatcher dispatcher;
    @Autowired
    private DeviceChannelHolder channels;

    @Autowired
    private PushMessageService pushMessageService;
    @Autowired
    private NettyPushDeliveryGateway deliveryGateway;
    @Autowired
    @Qualifier("deviceDatabaseExecutor")
    private Executor databaseExecutor;



    // 当Channel连接建立成功时(TCP三次握手成功时)会被触发
    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        // 创建该连接的会话并存到channel上
        ctx.channel().attr(DeviceSession.SESSION_KEY).set(new DeviceSession());
        log.info("Client connected: channelId={}, remote={}",
                ctx.channel().id().asShortText(), ctx.channel().remoteAddress());
        ctx.fireChannelActive();
    }

    // 当连接上接收到新的数据，经过decode解码之后会被触发
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, PushFrame frame) {
        Channel channel = ctx.channel();
        // 读取会话
        DeviceSession session = channel.attr(DeviceSession.SESSION_KEY).get();
        if (session == null || !channel.isActive()) {
            return;
        }

        FrameProcessor processor = dispatcher.get(frame.type());
        log.debug("Received frame: channelId={}, deviceId={}, type={}, phase={}",
                channel.id().asShortText(), session.getDeviceId(), frame.type(), processor.phase());
        final Object request;
        // 判断是否为握手阶段，该阶段两件事：1注册，2请求上线
        if (processor.phase() == FrameProcessor.Phase.HANDSHAKE) {
            if (session.isOnline()) {
                throw new CorruptedFrameException("session already open " + frame.type());
            }
            request = session.tryBeginHandshake();
            if (request == null) {
                throw new CorruptedFrameException("handshake already pending: " + frame.type());
            }
        } else {
            if (!session.isOnline())
                throw new CorruptedFrameException("session is not open: " + frame.type());

            request = null;
        }

        // TODO 已经上线ONLINE阶段，

        processor.process(frame, session).whenCompleteAsync(
                (result, error) -> completeFrame(channel, session, request, result, error),
                channel.eventLoop());
    }

    // 处理完整帧
    private void completeFrame(
            Channel channel,
            DeviceSession session,
            Object request,
            FrameProcessor.Result result,
            Throwable error) {
        if (!isCurrent(channel, session, request)) {
            return;
        }
        if (error != null) {
            closeForFailure(channel, error);
            return;
        }
        if (result == null || result.response() == null) {
            if (request != null) {
                session.finishHandshake();
            }
            return;
        }
        channel.writeAndFlush(result.response()).addListener((ChannelFutureListener) write -> {
            if (!write.isSuccess()) {
                closeForFailure(channel, write.cause());
                return;
            }

            if (!isCurrent(channel, session, request)) {
                return;
            }

            log.debug("Sent response: channelId={}, deviceId={}, type={}, openSession={}",
                    channel.id().asShortText(), session.getDeviceId(),
                    result.response().type(), result.openSession());

            if (request != null) {
                session.finishHandshake();
            }

            if (result.openSession()) {
                if (result.openDeviceId() == null || !session.identify(result.openDeviceId())) {
                    closeForFailure(channel, new CorruptedFrameException("deviceId mismatch"));
                    return;
                }
                session.markOnline();
                channels.bind(session.getDeviceId(), channel);
                log.info("Device session online: channelId={}, deviceId={}",
                        channel.id().asShortText(), session.getDeviceId());
                // 第一次上线从数据库拉取所有没有发送的消息，发送到客户端
                loadAndEnqueuePendingMessages(channel, session);
            }
        });
    }

    private void loadAndEnqueuePendingMessages(Channel channel, DeviceSession session) {
        String deviceId = session.getDeviceId();
        // 有返回值的异步写法
        CompletableFuture.supplyAsync(
                () -> pushMessageService.findPendingMessages(deviceId), databaseExecutor)
                // 表示无论是成功还是抛出异常都走这里
                .whenCompleteAsync((pending, error) -> {
                   // 查库失败了，抛出异常
                   if (error != null) {
                       log.warn("Failed to load pending messages: deviceId={}", deviceId, error);
                       return;
                   }
                   // 入队发送frame数据
                   deliveryGateway.enqueueAndDrain(channel, pending);
                }, channel.eventLoop());
    }

    private static boolean isCurrent(Channel channel, DeviceSession session, Object request) {
        return channel.isActive()
                && channel.attr(DeviceSession.SESSION_KEY).get() == session
                && (request == null || session.isPendingHandshake(request));
    }

    // 当channel断开时触发
    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        Channel channel = ctx.channel();
        DeviceSession session = channel.attr(DeviceSession.SESSION_KEY).getAndSet(null);
        String deviceId = session != null ? session.getDeviceId() : null;
        boolean wasOnline = session != null && session.isOnline();
        if (session != null) {
            if (wasOnline) {
                channels.unBind(deviceId, channel);
            }
            session.disconnected();
        }
        log.info("Client disconnected: channelId={}, remote={}, deviceId={}, wasOnline={}",
                channel.id().asShortText(), channel.remoteAddress(), deviceId, wasOnline);

        ctx.fireChannelInactive();
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        // 如果是读空闲超时事件则关闭该连接
        if (evt instanceof IdleStateEvent event && event.state() == IdleState.READER_IDLE) {
            Channel channel = ctx.channel();
            DeviceSession session = channel.attr(DeviceSession.SESSION_KEY).get();
            String deviceId = session != null ? session.getDeviceId() : null;
            boolean online = session != null && session.isOnline();
            log.info("Closing idle connection: channelId={}, remote={}, deviceId={}, online={}",
                    channel.id().asShortText(), channel.remoteAddress(), deviceId, online);
            ctx.close();
            return;
        }
        super.userEventTriggered(ctx, evt);
    }

    //  当Netty 的 Pipeline 在处理数据的任何阶段抛出未捕获的异常时，就会触发此方法。
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        closeForFailure(ctx.channel(), cause);
    }

    private static void closeForFailure(Channel channel, Throwable cause) {
        if (cause instanceof CorruptedFrameException) {
            log.debug("Invalid push frame from {}", channel.remoteAddress(), cause);
        } else {
            log.warn("Push connection failed: {}", channel.remoteAddress(), cause);
        }

        channel.close();
    }
}
