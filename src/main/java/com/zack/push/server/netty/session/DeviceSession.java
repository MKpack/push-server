package com.zack.push.server.netty.session;

/**
 * 一个channel 连接对应一个 session
 * 会话存储关于这个连接的一些上下文
 */
public final class DeviceSession {
    private String deviceId;
    private Object handshakePending;
    private boolean online;

    public String getDeviceId() {
        return deviceId;
    }

    public boolean identify(String id) {
        if (deviceId != null && !deviceId.equals(id)) {
            return false;
        }
        deviceId = id;
        return true;
    }

    public boolean isOnline() {
        return online;
    }

    public void markOnline() {
        this.online = true;
    }

    public Object tryBeginHandshake() {
        if (handshakePending != null) {
            return null;
        }

        handshakePending = new Object();
        return handshakePending;
    }

    public boolean isPendingHandshake(Object request) {
        return handshakePending != null && handshakePending == request;
    }

    public void finishHandshake() {
        handshakePending = null;
    }

    public void disconnected() {
        handshakePending = null;
        online = false;
    }
}
