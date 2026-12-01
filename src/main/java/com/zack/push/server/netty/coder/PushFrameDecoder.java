package com.zack.push.server.netty.coder;

import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.CorruptedFrameException;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.zack.push.server.protocol.PushFrame.*;

public class PushFrameDecoder extends ByteToMessageDecoder {
    @Override
    protected void decode(ChannelHandlerContext channelHandlerContext, ByteBuf byteBuf, List<Object> list) {
        // 如果不足头包个数，等待更多字节
        if (byteBuf.readableBytes() < HEADER_SIZE) {
            return;
        }

        // 判断开始的第一个Int不是MAGIC，或者第四个字节是VERSION则退回丢弃
        int start = byteBuf.readerIndex();
        if (byteBuf.getInt(start) != MAGIC || byteBuf.getUnsignedByte(start + 4) != VERSION) {
            throw new CorruptedFrameException("Invalid MAGIC or VERSION");
        }

        // 取出type
        PushFrameType type = PushFrameType.fromCode(byteBuf.getUnsignedByte(start + 5));
        if (type == null) {
            throw new CorruptedFrameException("Invalid type, length or messageId");
        }

        int bodyLength = type.getBodyLength();
        if (byteBuf.readableBytes() < HEADER_SIZE + bodyLength) {
            return;
        }

        byteBuf.skipBytes(HEADER_SIZE);
        byte[] body = new byte[(int) bodyLength];
        byteBuf.readBytes(body);
        list.add(new PushFrame(type, body));
    }
}
