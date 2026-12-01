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
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.regex.Pattern;

@Component
public class DeviceRegisterProcessor implements FrameProcessor {
    private static final Logger log =
            LoggerFactory.getLogger(DeviceRegisterProcessor.class);

    private static final int OK = 0;
    private static final int TEMPORARILY_UNAVAILABLE = 2001;

    private static final Pattern DEVICE_ID = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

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
    public void process(PushFrame frame, DeviceSession deviceSession) {
        String deviceId = new String(frame.body(), StandardCharsets.US_ASCII);
        if (!DEVICE_ID.matcher(deviceId).matches()) {
            throw new CorruptedFrameException("invalid deviceId");
        }
        deviceSession.identify(deviceId);

        CompletableFuture<Void> registration;
        try {
            registration = CompletableFuture.runAsync(
                    () -> deviceService.registerDevice(deviceId), databaseExecutor);
        } catch (RejectedExecutionException e) {
            registration = CompletableFuture.failedFuture(e);
        }

        deviceSession.completeHandshakeWhen(
                registration,
                ignored -> deviceSession.reply(result(OK)),
                error -> {
                    log.warn("Device registration failed", error);
                    deviceSession.reply(result(TEMPORARILY_UNAVAILABLE));
                });
    }

    private static PushFrame result(int code) {
        byte[] body = {(byte) (code >>> 8), (byte) code};
        return new PushFrame(PushFrameType.DEVICE_REGISTER_RESULT, body);
    }
}
