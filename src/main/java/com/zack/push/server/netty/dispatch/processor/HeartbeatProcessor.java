package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import io.netty.handler.codec.CorruptedFrameException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

@Component
public class HeartbeatProcessor implements FrameProcessor {
    private static final Logger log = LoggerFactory.getLogger(HeartbeatProcessor.class);
    private static final byte[] EMPTY_BODY = new byte[0];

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
        if (frame.body().length != 0) {
            throw new CorruptedFrameException("Invalid heartbeat body length: " + frame.body().length);
        }
        log.debug("Received HEARTBEAT: deviceId={}", deviceSession.getDeviceId());
        return CompletableFuture.completedFuture(
                Result.reply(new PushFrame(PushFrameType.HEARTBEAT_REPLY, EMPTY_BODY)));
    }
}
