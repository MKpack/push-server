package com.zack.push.server.netty.delivery;

import com.zack.push.server.entity.PushMessage;
import com.zack.push.server.netty.session.DeviceChannelHolder;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushPayloadCodec;
import com.zack.push.server.service.PushDeliveryGateway;
import io.netty.channel.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class NettyPushDeliveryGateway implements PushDeliveryGateway {
    private static final Logger log = LoggerFactory.getLogger(NettyPushDeliveryGateway.class);

    @Autowired
    private DeviceChannelHolder channelHolder;

    @Override
    public void enqueueIfOnline(PushMessage message) {
        Channel channel = channelHolder.getChannel(message.getDeviceId());
        if (channel == null || !channel.isActive()) {
            return;
        }
        channel.eventLoop().execute(() -> enqueueAndDrain(channel, List.of(message)));
    }

    public void enqueueAndDrain(Channel channel, List<PushMessage> messages) {
        if (messages == null || messages.isEmpty() || !channel.isActive()) {
            return;
        }
        DeviceSession session = channel.attr(DeviceSession.SESSION_KEY).get();
        if (session == null || !session.isOnline()) {
            return;
        }

        for (PushMessage msg : messages) {
            session.enqueueMessage(msg);
        }
        drainOutboundQueue(channel, session);
    }

    private void drainOutboundQueue(Channel channel, DeviceSession session) {
        PushMessage next;
        while ((next = session.pollNextMessage()) != null) {
            channel.writeAndFlush(PushPayloadCodec.encodePushDeliver(next));
            log.info("Sent PUSH_DELIVER: deviceId={}, msgId={}, targetPkg={}",
                    session.getDeviceId(), next.getMsgId(), next.getTargetPkg());
        }
    }
}
