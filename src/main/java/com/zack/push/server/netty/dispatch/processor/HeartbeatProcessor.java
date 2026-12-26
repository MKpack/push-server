package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import com.zack.push.server.protocol.PushPayloadCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

@Component
public class HeartbeatProcessor implements FrameProcessor {
    private static final Logger log = LoggerFactory.getLogger(HeartbeatProcessor.class);

    @Override
    public PushFrameType supportType() {
        return PushFrameType.HEARTBEAT;
    }

    @Override
    public Phase phase() {
        return Phase.ONLINE;
    }

    @Override
    public CompletionStage<Result> process(PushFrame frame, DeviceSession deviceSession) {
        PushPayloadCodec.validateEmptyBody(frame);
        log.debug("Received HEARTBEAT: deviceId={}", deviceSession.getDeviceId());
        return CompletableFuture.completedFuture(Result.reply(PushPayloadCodec.encodeHeartbeatReply()));
    }
}
