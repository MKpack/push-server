package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import com.zack.push.server.protocol.PushResultCode;
import com.zack.push.server.service.DeviceService;
import io.netty.handler.codec.CorruptedFrameException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Component
public class SessionOpenProcessor implements FrameProcessor {
    private static final Logger log = LoggerFactory.getLogger(SessionOpenProcessor.class);

    private final DeviceService deviceService;
    private final Executor databaseExecutor;

    public SessionOpenProcessor(DeviceService deviceService,
                                @Qualifier("deviceDatabaseExecutor") Executor databaseExecutor) {
        this.deviceService = deviceService;
        this.databaseExecutor = databaseExecutor;
    }

    @Override
    public PushFrameType supportType() {
        return PushFrameType.SESSION_OPEN;
    }

    @Override
    public Phase phase() {
        return Phase.HANDSHAKE;
    }

    @Override
    public CompletionStage<Result> process(PushFrame frame, DeviceSession deviceSession) {
        if (frame.body().length != 36) {
            throw new CorruptedFrameException("Invalid deviceId length: " + frame.body().length);
        }
        String deviceId = new String(frame.body(), StandardCharsets.US_ASCII);
        log.info("Processing SESSION_OPEN: deviceId={}", deviceId);

        CompletableFuture<Boolean> lookup;
        try {
            lookup = CompletableFuture.supplyAsync(
                    () -> deviceService.isRegistered(deviceId), databaseExecutor);
        } catch (RejectedExecutionException e) {
            lookup = CompletableFuture.failedFuture(e);
        }
        return lookup.handle((registered, error) -> {
            if (error != null) {
                log.warn("Device lookup failed during session open: deviceId={}", deviceId, error);
                return rejected(PushResultCode.TEMPORARILY_UNAVAILABLE);
            }
            if (!registered) {
                log.info("Session open rejected (not registered): deviceId={}, code={}",
                        deviceId, PushResultCode.DEVICE_NOT_REGISTERED.getCode());
                return rejected(PushResultCode.DEVICE_NOT_REGISTERED);
            }
            log.info("Session open approved (SESSION_READY): deviceId={}", deviceId);
            return Result.open(new PushFrame(PushFrameType.SESSION_READY, new byte[0]), deviceId);
        });
    }

    private static Result rejected(PushResultCode resultCode) {
        return Result.handshake(new PushFrame(PushFrameType.SESSION_REJECTED, resultCode.toBytes()));
    }
}
