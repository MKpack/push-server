package com.zack.push.server.netty.coder;

import com.zack.push.server.protocol.PushFrame;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import io.netty.channel.ChannelHandler;
import org.springframework.stereotype.Component;

/**
 * 编码器，全局唯一，所有帧都在这里被编码发出
 */
@Component
@ChannelHandler.Sharable
public final class PushFrameEncoder extends MessageToByteEncoder<PushFrame> {
    @Override
    protected void encode(ChannelHandlerContext ctx, PushFrame frame, ByteBuf out) {
        byte[] body = frame.body();
        if (body.length > PushFrame.MAX_BODY_SIZE) {
            throw new IllegalArgumentException("Frame body too large: " + body.length);
        }
        out.writeInt(PushFrame.MAGIC);
        out.writeByte(PushFrame.VERSION);
        out.writeByte(frame.type().getCode());
        out.writeInt(body.length);
        out.writeBytes(body);
    }
}