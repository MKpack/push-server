package com.zack.push.server.netty;

import com.zack.push.server.netty.coder.PushFrameDecoder;
import com.zack.push.server.netty.coder.PushFrameEncoder;
import com.zack.push.server.netty.handler.DeviceSessionHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 所有连接数据都会经过这里的处理
 */
@Component
public class ServerChannelInitializer extends ChannelInitializer<SocketChannel> {
    private final PushFrameEncoder encoder;
    private final DeviceSessionHandler sessionHandler;

    public ServerChannelInitializer(PushFrameEncoder encoder, DeviceSessionHandler deviceSessionHandler) {
        this.encoder = encoder;
        this.sessionHandler = deviceSessionHandler;
    }

    @Override
    protected void initChannel(SocketChannel socketChannel) throws Exception {
        socketChannel.pipeline().addLast(new PushFrameDecoder(), encoder, sessionHandler);
    }
}
