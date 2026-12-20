package com.zack.push.server.netty.coder;

import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.CorruptedFrameException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

import static com.zack.push.server.protocol.PushFrame.*;

/**
 * 解码器，所有接收到的帧都在这里被解码成数据，然后进行分发处理；
 * 这个decoder不可以全局唯一，因为tcp字节流，这个decoder是会持有状态的，
 * 他是每个connection一个；
 */
public class PushFrameDecoder extends ByteToMessageDecoder {
    private static final Logger log = LoggerFactory.getLogger(PushFrameDecoder.class);

    @Override
    protected void decode(ChannelHandlerContext channelHandlerContext,
                          ByteBuf byteBuf, List<Object> list) {
        // 如果不足头包个数，等待更多字节
        if (byteBuf.readableBytes() < HEADER_SIZE) {
            return;
        }

        // 判断开始的第一个Int不是MAGIC，或者第四个字节不是VERSION则退回丢弃
        int start = byteBuf.readerIndex();
        int magic = byteBuf.getInt(start);
        int version = byteBuf.getUnsignedByte(start + 4);
        if (magic != MAGIC || version != VERSION) {
            log.warn("Invalid frame header from {}: magic=0x{}, version={}",
                    channelHandlerContext.channel().remoteAddress(),
                    Integer.toHexString(magic), version);
            throw new CorruptedFrameException("Invalid MAGIC or VERSION");
        }

        // 取出type
        int typeCode = byteBuf.getUnsignedByte(start + 5);
        PushFrameType type = PushFrameType.fromCode(typeCode);
        if (type == null) {
            log.warn("Unknown frame type from {}: typeCode=0x{}",
                    channelHandlerContext.channel().remoteAddress(),
                    Integer.toHexString(typeCode));
            throw new CorruptedFrameException("Invalid type, length or messageId");
        }

        // 从第6个字节开始读后面length的长度 MAGIC（4）+ VERSION（1）+ TYPE（1）
        int bodyLength = byteBuf.getInt(start + 6);
        if (bodyLength < 0 || bodyLength > MAX_BODY_SIZE) {
            log.warn("Invalid frame body length from {}: type={}, length={}",
                    channelHandlerContext.channel().remoteAddress(), type, bodyLength);
            throw new CorruptedFrameException("Invalid body length: " + bodyLength);
        }

        // 如果可读的帧小于该帧应有的真实长度，则判帧不全返回
        if (byteBuf.readableBytes() < HEADER_SIZE + bodyLength) {
            return;
        }

        // 读帧的BODY内容
        byteBuf.skipBytes(HEADER_SIZE);
        byte[] body = new byte[bodyLength];
        byteBuf.readBytes(body);
        list.add(new PushFrame(type, body));
    }
}
