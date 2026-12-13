package com.zack.push.server.protocol;

public enum PushFrameType {
    SESSION_OPEN(0x01),
    SESSION_READY(0x02),
    HEARTBEAT(0x03),
    HEARTBEAT_REPLY(0x04),
    DEVICE_REGISTER(0x05),
    DEVICE_REGISTER_RESULT(0x06),
    SESSION_REJECTED(0x07);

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
