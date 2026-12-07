package com.zack.push.server.netty.handler;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.dispatch.FrameProcessorDispatcher;
import com.zack.push.server.netty.session.DeviceChannelHolder;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import io.netty.channel.*;
import io.netty.handler.codec.CorruptedFrameException;
import io.netty.util.AttributeKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;


// 全局共享单例
@Component
@ChannelHandler.Sharable
public class DeviceSessionHandler extends SimpleChannelInboundHandler<PushFrame> {

    private static final Logger log = LoggerFactory.getLogger(DeviceSessionHandler.class);

    private static final AttributeKey<DeviceSession> SESSION_KEY =
            AttributeKey.valueOf(DeviceSessionHandler.class, "session");

    private final FrameProcessorDispatcher dispatcher;
    private final DeviceChannelHolder channels;



    public DeviceSessionHandler(FrameProcessorDispatcher dispatcher, DeviceChannelHolder channels) {
        this.dispatcher = dispatcher;
        this.channels = channels;
    }

    // 当Channel连接建立成功时(TCP三次握手成功时)会被触发
    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        // 创建该连接的会话并存到channel上
        ctx.channel().attr(SESSION_KEY).set(new DeviceSession());
        ctx.fireChannelActive();
    }

    // 当连接上接收到新的数据，经过decode解码之后会被触发
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, PushFrame frame) {
        Channel channel = ctx.channel();
        // 读取会话
        DeviceSession session = channel.attr(SESSION_KEY).get();
        if (session == null || !channel.isActive()) {
            return;
        }

        FrameProcessor processor = dispatcher.get(frame.type());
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
        channel.writeAndFlush(result.response()).addListener((ChannelFutureListener) write -> {
            if (!write.isSuccess()) {
                closeForFailure(channel, write.cause());
                return;
            }

            if (!isCurrent(channel, session, request)) {
                return;
            }

            if (request != null) {
                session.finishHandshake();
            }

            if (result != null) {
                session.markOnline();
                channels.bind(session.getDeviceId(),  channel);
            }
        });
    }

    private static boolean isCurrent(Channel channel, DeviceSession session, Object request) {
        return channel.isActive()
                && channel.attr(SESSION_KEY).get() == session
                && (request == null || session.isPendingHandshake(request));
    }

    // 当channel断开时触发
    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        Channel channel = ctx.channel();
        DeviceSession session = channel.attr(SESSION_KEY).getAndSet(null);
        if (session != null) {
            if (session.isOnline()) {
                channels.unBind(session.getDeviceId(), channel);
            }
            session.disconnected();
        }

        ctx.fireChannelInactive();
    }

    //  当Netty 的 Pipeline 在处理数据的任何阶段抛出未捕获的异常时，就会触发此方法。
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        if (cause instanceof CorruptedFrameException) {
            log.debug("Invalid push frame from {}", ctx.channel().remoteAddress(), cause);
        } else {
            log.warn("Push connection failed: {}", ctx.channel().remoteAddress(), cause);
        }
        ctx.close();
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
