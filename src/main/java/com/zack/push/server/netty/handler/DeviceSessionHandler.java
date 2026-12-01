package com.zack.push.server.netty.handler;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.dispatch.FrameProcessorDispatcher;
import com.zack.push.server.netty.session.DeviceChannelHolder;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.service.DeviceService;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.CorruptedFrameException;
import io.netty.util.AttributeKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;


// 全局共享单例
@Component
@ChannelHandler.Sharable
public class DeviceSessionHandler extends SimpleChannelInboundHandler<PushFrame> {

    private final Logger log = LoggerFactory.getLogger(DeviceSessionHandler.class);

    private static final AttributeKey<DeviceSession> SESSION_KEY =
            AttributeKey.valueOf(DeviceSessionHandler.class, "session");

    private final FrameProcessorDispatcher dispatcher;
    private final DeviceChannelHolder channels;


    private String deviceId;
    private boolean requestPending;
    private boolean ready;

    public DeviceSessionHandler(FrameProcessorDispatcher dispatcher, DeviceChannelHolder channels) {
        this.dispatcher = dispatcher;
        this.channels = channels;
    }

    // 当Channel连接建立成功时(TCP三次握手成功时)会被触发
    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        ctx.channel().attr(SESSION_KEY).set(new DeviceSession(ctx, channels));
        ctx.fireChannelActive();
    }

    // 当连接上接收到新的数据，经过decode解码之后会被触发
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, PushFrame frame) {
        DeviceSession session = ctx.channel().attr(SESSION_KEY).get();
        if (session == null || !ctx.channel().isActive()) {
            return;
        }

        FrameProcessor processor = dispatcher.get(frame.type());
        if (processor.phase() == FrameProcessor.Phase.HANDSHAKE) {
            if (session.isOnline() || !session.tryBeginHandshake()) {
                throw new CorruptedFrameException("unexpected handshake frame: " + frame.type());
            }
        } else if (!session.isOnline()) {
            throw new CorruptedFrameException("session is not open: " + frame.type());
        }

        processor.process(frame, session);
    }

    // 当channel断开时触发
    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        DeviceSession session = ctx.channel().attr(SESSION_KEY).getAndSet(null);
        if (session != null) {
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
}
