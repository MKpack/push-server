package com.zack.push.server.protocol;

/**
 * 二进制帧，帧头依次为 4 字节魔数、1 字节版本和 1 字节类型 4 字节LENGTH。
 * 载荷长度由帧类型决定。
 */
public record PushFrame(PushFrameType type, byte[] body) {
    public static final int MAGIC = 0x50555348; // PUSH
    public static final int VERSION = 1;
    public static final int HEADER_SIZE = 10;
    // 设置最大接收长度，防止OOM攻击
    public static final int MAX_BODY_SIZE = 64 * 1024;
}
