package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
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
import java.util.regex.Pattern;

@Component
public class DeviceRegisterProcessor implements FrameProcessor {
    private static final Logger log =
            LoggerFactory.getLogger(DeviceRegisterProcessor.class);

    private static final int OK = 0;
    private static final int TEMPORARILY_UNAVAILABLE = 2001;

    private final DeviceService deviceService;
    private final Executor databaseExecutor;

    public DeviceRegisterProcessor(
            DeviceService deviceService,
            @Qualifier("deviceDatabaseExecutor") Executor databaseExecutor) {
        this.deviceService = deviceService;
        this.databaseExecutor = databaseExecutor;
    }


    @Override
    public PushFrameType supportType() {
        return PushFrameType.DEVICE_REGISTER;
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
        log.info("Processing DEVICE_REGISTER: deviceId={}", deviceId);

        deviceSession.identify(deviceId);

        CompletableFuture<Void> registration;
        try {
            registration = CompletableFuture.runAsync(
                    () -> deviceService.registerDevice(deviceId), databaseExecutor);
        } catch (RejectedExecutionException e) {
            registration = CompletableFuture.failedFuture(e);
        }

        return registration.handle((ignored, error) -> {
            if (error != null) {
                log.warn("Device registration failed: deviceId={}", deviceId, error);
                return result(TEMPORARILY_UNAVAILABLE);
            }
            log.info("Device registered successfully: deviceId={}", deviceId);
            return result(OK);
        });
    }

    private static Result result(int code) {
        byte[] body = {(byte) (code >>> 8), (byte) code};
        return new Result(new PushFrame(PushFrameType.DEVICE_REGISTER_RESULT, body), false);
    }
}
