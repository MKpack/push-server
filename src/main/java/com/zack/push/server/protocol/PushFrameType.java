package com.zack.push.server.protocol;

public enum PushFrameType {
    SESSION_OPEN(0x01, 36),
    SESSION_READY(0x02, 0),
    HEARTBEAT(0x03, 0),
    HEARTBEAT_REPLY(0x04, 0),
    DEVICE_REGISTER(0x05, 36),
    DEVICE_REGISTER_RESULT(0x06, 2),
    SESSION_REJECTED(0x07, 2);

    private static final PushFrameType[] TYPES = values();

    private final int code;
    private final int bodyLength;

    PushFrameType(int code, int bodyLength) {
        this.code = code;
        this.bodyLength = bodyLength;
    }

    public int getCode() {
        return code;
    }

    public int getBodyLength() {
        return bodyLength;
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
