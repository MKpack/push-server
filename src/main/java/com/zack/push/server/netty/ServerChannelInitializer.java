package com.zack.push.server.netty;

import com.zack.push.server.netty.coder.PushFrameDecoder;
import com.zack.push.server.netty.coder.PushFrameEncoder;
import com.zack.push.server.netty.handler.DeviceSessionHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 所有连接数据都会经过这里的处理
 */
@Component
public class ServerChannelInitializer extends ChannelInitializer<SocketChannel> {
    private final PushFrameEncoder encoder;
    private final DeviceSessionHandler sessionHandler;
    private final int readerIdleSeconds;

    public ServerChannelInitializer(
            PushFrameEncoder encoder,
            DeviceSessionHandler deviceSessionHandler,
            @Value("${push.netty.reader-idle-seconds:90}") int readerIdleSeconds) {
        this.encoder = encoder;
        this.sessionHandler = deviceSessionHandler;
        this.readerIdleSeconds = readerIdleSeconds;
    }

    @Override
    protected void initChannel(SocketChannel socketChannel) throws Exception {
        socketChannel.pipeline().addLast(
                new IdleStateHandler(readerIdleSeconds, 0, 0, TimeUnit.SECONDS),
                new PushFrameDecoder(),
                encoder,
                sessionHandler
        );
    }
}
