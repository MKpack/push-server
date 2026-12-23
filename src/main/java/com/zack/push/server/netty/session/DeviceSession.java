package com.zack.push.server.netty.session;

import com.zack.push.server.entity.PushMessage;
import io.netty.util.AttributeKey;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * 一个channel 连接对应一个 session
 * 会话存储关于这个连接的一些上下文
 */
public final class DeviceSession {
    public static final AttributeKey<DeviceSession> SESSION_KEY =
            AttributeKey.valueOf(DeviceSession.class, "session");

    private String deviceId;
    private Object handshakePending;
    private boolean online;

    // 该连接维护的待发送消息队列
    private final ArrayDeque<PushMessage> outboundQueue = new ArrayDeque<>();
    // 已入队或已发出待ACK的msgId集合，防止“上线查库 + 并发新消息”重复排入
    private final Set<Long> trackedMsgIds = new HashSet<>();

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

    public boolean enqueueMessage(PushMessage message) {
        if (!trackedMsgIds.add(message.getMsgId())) {
            return false;
        }
        outboundQueue.offer(message);
        return true;
    }

    public PushMessage pollNextMessage() {
        return outboundQueue.poll();
    }

    public void acknowledgeMessage(long msgId) {
        trackedMsgIds.remove(msgId);
    }

    public void disconnected() {
        handshakePending = null;
        online = false;
        outboundQueue.clear();
        trackedMsgIds.clear();
    }
}
