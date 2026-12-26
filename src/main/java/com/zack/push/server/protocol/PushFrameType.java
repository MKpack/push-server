package com.zack.push.server.protocol;

public enum PushFrameType {

    // 0x1x: 注册与会话
    DEVICE_REGISTER(0x11),
    DEVICE_REGISTER_RESULT(0x12),
    SESSION_OPEN(0x13),
    SESSION_READY(0x14),
    SESSION_REJECTED(0x15),

    // 0x2x: 心跳保活
    HEARTBEAT(0x21),
    HEARTBEAT_REPLY(0x22),

    // 0x3x: 推送消息
    PUSH_DELIVER(0x31),
    PUSH_ACK(0x32),

    // 0x4x: 应用注册
    APP_REGISTER(0x41),
    APP_REGISTER_RESULT(0x42),
    ;

    private static final PushFrameType[] TYPES = values();

    private final int code;

    PushFrameType(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static PushFrameType fromCode(int code) {
        for (PushFrameType type : TYPES) {
            if (type.code == code) {
                return type;
            }
        }
        return null;
    }
}
