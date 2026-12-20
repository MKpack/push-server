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
public class DeviceRegisterProcessor implements FrameProcessor {
    private static final Logger log =
            LoggerFactory.getLogger(DeviceRegisterProcessor.class);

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

    /**
     * 设备注册并上线
     * @param frame
     * @param deviceSession
     * @return
     */
    @Override
    public CompletionStage<Result> process(PushFrame frame, DeviceSession deviceSession) {
        if (frame.body().length != 36) {
            throw new CorruptedFrameException("Invalid installUuid length: " + frame.body().length);
        }
        // 拿出installUuid安装凭证
        String installUuid = new String(frame.body(), StandardCharsets.US_ASCII);
        log.info("Processing DEVICE_REGISTER: installUuid={}", installUuid);

        CompletableFuture<String> registration;
        try {
            registration = CompletableFuture.supplyAsync(
                    () -> deviceService.registerDevice(installUuid), databaseExecutor);
        } catch (RejectedExecutionException e) {
            registration = CompletableFuture.failedFuture(e);
        }

        return registration.handle((deviceId, error) -> {
            if (error != null) {
                log.warn("Device registration failed: installUuid={}", installUuid, error);
                return failed(PushResultCode.TEMPORARILY_UNAVAILABLE);
            }
            log.info("Device registered and online: installUuid={}, deviceId={}", installUuid, deviceId);
            return registeredAndOpen(deviceId);
        });
    }

    private static Result registeredAndOpen(String deviceId) {
        byte[] codeBytes = PushResultCode.OK.toBytes();
        byte[] idBytes = deviceId.getBytes(StandardCharsets.US_ASCII);
        byte[] body = new byte[codeBytes.length + idBytes.length];
        System.arraycopy(codeBytes, 0, body, 0, codeBytes.length);
        System.arraycopy(idBytes, 0, body, codeBytes.length, idBytes.length);
        return Result.open(new PushFrame(PushFrameType.DEVICE_REGISTER_RESULT, body), deviceId);
    }

    private static Result failed(PushResultCode resultCode) {
        return Result.handshake(new PushFrame(PushFrameType.DEVICE_REGISTER_RESULT, resultCode.toBytes()));
    }
}
