package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import com.zack.push.server.service.PushMessageService;
import io.netty.handler.codec.CorruptedFrameException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;

@Component
public class PushAckProcessor implements FrameProcessor {
    private static final Logger log = LoggerFactory.getLogger(PushAckProcessor.class);

    @Autowired
    private PushMessageService pushMessageService;

    @Autowired
    @Qualifier("deviceDatabaseExecutor")
    private Executor databaseExecutor;

    @Override
    public PushFrameType supportType() {
        return PushFrameType.PUSH_ACK;
    }

    @Override
    public Phase phase() {
        return Phase.ONLINE;
    }

    @Override
    public CompletionStage<Result> process(PushFrame frame, DeviceSession deviceSession) {
        if (frame.body().length != 8) {
            throw new CorruptedFrameException("Invalid PUSH_ACK body length: " + frame.body().length);
        }
        long msgId = ByteBuffer.wrap(frame.body()).getLong();
        String deviceId = deviceSession.getDeviceId();
        deviceSession.acknowledgeMessage(msgId);

        // 无返回值的异步写法
        return CompletableFuture.runAsync(
                        () -> pushMessageService.markDelivered(deviceId, msgId), databaseExecutor)
                .handle((ignored, error) -> {
                    if (error != null) {
                        log.warn("Failed to mark message delivered: deviceId={}, msgId={}", deviceId, msgId, error);
                    }
                    return Result.noReply();
                });
    }
}