package com.zack.push.server.service;

import com.zack.push.server.entity.PushMessage;

/**
 * Service 层向 Netty 层投递消息的抽象边界，避免 Service 层直接拼装协议帧或操作 Channel。
 */
public interface PushDeliveryGateway {
    /**
     * 如果目标设备当前在线，将消息排入该连接的发送队列等待下发；离线则忽略（消息已持久化）。
     */
    void enqueueIfOnline(PushMessage message);
}
