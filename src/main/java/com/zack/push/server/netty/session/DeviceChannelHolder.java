package com.zack.push.server.netty.session;

import io.netty.channel.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class DeviceChannelHolder {
    private static final Logger log = LoggerFactory.getLogger(DeviceChannelHolder.class);

    private final ConcurrentMap<String, Channel> channels =
            new ConcurrentHashMap<String, Channel>();

    public void bind(String deviceId, Channel channel) {
        Channel previous = channels.put(deviceId, channel);
        // 设备快速重连，断开前一个连接
        if (previous != null && previous != channel) {
            log.info("Replacing previous channel for deviceId={}: oldChannelId={}, newChannelId={}",
                    deviceId, previous.id().asShortText(), channel.id().asShortText());
            previous.close();
        }
        log.debug("Channel bound: deviceId={}, channelId={}, onlineCount={}",
                deviceId, channel.id().asShortText(), channels.size());
    }

    public Channel getChannel(String deviceId) {
        return channels.get(deviceId);
    }

    public void unBind(String deviceId, Channel channel) {
        boolean removed = channels.remove(deviceId, channel);
        log.debug("Channel unbound: deviceId={}, channelId={}, removed={}, onlineCount={}",
                deviceId, channel.id().asShortText(), removed, channels.size());
    }
}
