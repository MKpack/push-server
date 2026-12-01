package com.zack.push.server.netty.session;

import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.CorruptedFrameException;

import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

/**
 * 一个channel 连接对应一个 session
 * 会话存储关于这个连接的一些上下文
 */
public final class DeviceSession {
    private final ChannelHandlerContext ctx;
    private final DeviceChannelHolder channels;

    private String deviceId;
    private Object handshakePending;
    private boolean online;

    public DeviceSession(ChannelHandlerContext ctx, DeviceChannelHolder channels) {
        this.ctx = ctx;
        this.channels = channels;
    }

    public boolean tryBeginHandshake() {
        if (handshakePending != null) {
            return false;
        }
        handshakePending = new Object();
        return true;
    }

    public void identify(String id) {
        if (deviceId != null && !deviceId.equals(id)) {
            throw new CorruptedFrameException("deviceId changed on the same connection");
        }
        deviceId = id;
    }

    public boolean isOnline() {
        return online;
    }

    public <T> void completeHandshakeWhen(
            CompletionStage<T> work,
            Consumer<? super T> onSuccess,
            Consumer<? super Throwable> onFailure) {
        Object request = handshakePending;
        work.whenCompleteAsync((result, error) -> {
            if (!ctx.channel().isActive() || request == null || handshakePending != request) {
                return;
            }

            handshakePending = null;
            if (error == null) {
                onSuccess.accept(result);
            } else {
                onFailure.accept(error);
            }
        }, ctx.executor());
    }

    public void open(String id) {
        deviceId = id;
        reply(new PushFrame(PushFrameType.SESSION_READY, new byte[0]));
        if (ctx.channel().isActive()) {
            online = true;
            channels.bind(id, ctx.channel());
        }
    }

    public void reply(PushFrame response) {
        ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE_ON_FAILURE);
    }

    public void disconnected() {
        handshakePending = null;
        online = false;
        if (deviceId != null) {
            channels.unBind(deviceId, ctx.channel());
        }
    }
}
