package com.zack.push.server.protocol;

public enum PushResultCode {
    OK(0),
    DEVICE_NOT_REGISTERED(1001),
    APP_AUTH_FAILED(1002),
    TEMPORARILY_UNAVAILABLE(2001);

    private final int code;

    PushResultCode(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public byte[] toBytes() {
        return new byte[]{(byte) (code >>> 8), (byte) code};
    }
}
