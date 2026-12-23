package com.zack.push.server.netty.delivery;

import com.zack.push.server.entity.PushMessage;
import com.zack.push.server.netty.session.DeviceChannelHolder;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import com.zack.push.server.service.PushDeliveryGateway;
import io.netty.channel.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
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
            channel.writeAndFlush(encodeDeliverFrame(next));
            log.info("Sent PUSH_DELIVER: deviceId={}, msgId={}, targetPkg = {}",
                    session.getDeviceId(), next.getMsgId(), next.getTargetPkg());
        }
    }

    private static PushFrame encodeDeliverFrame(PushMessage message) {
        byte[] pkgBytes = (message.getTargetPkg() == null ? "" : message.getTargetPkg()).getBytes(StandardCharsets.UTF_8);
        byte[] payloadBytes = (message.getPayload() == null ? "" : message.getPayload()).getBytes(StandardCharsets.UTF_8);

        ByteBuffer buf = ByteBuffer.allocate(8 + 2 + pkgBytes.length + payloadBytes.length);
        buf.putLong(message.getMsgId());
        buf.putShort((short) pkgBytes.length);
        buf.put(pkgBytes);
        buf.put(payloadBytes);
        return new PushFrame(PushFrameType.PUSH_DELIVER, buf.array());
    }
}
