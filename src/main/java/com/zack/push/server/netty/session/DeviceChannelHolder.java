package com.zack.push.server.netty.session;

import io.netty.channel.Channel;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class DeviceChannelHolder {
    private final ConcurrentMap<String, Channel> channels =
            new ConcurrentHashMap<String, Channel>();

    public void bind(String deviceId, Channel channel) {
        Channel previous = channels.put(deviceId, channel);
        // 设备快速重连，断开前一个连接
        if (previous != null && previous != channel) {
            previous.close();
        }
    }

    public Channel getChannel(String deviceId) {
        return channels.get(deviceId);
    }

    public void unBind(String deviceId, Channel channel) {
        channels.remove(deviceId, channel);
    }
}
