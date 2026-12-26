package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import com.zack.push.server.protocol.PushPayloadCodec;
import com.zack.push.server.protocol.PushResultCode;
import com.zack.push.server.service.DeviceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Component
public class DeviceRegisterProcessor implements FrameProcessor {
    private static final Logger log = LoggerFactory.getLogger(DeviceRegisterProcessor.class);

    @Autowired
    private DeviceService deviceService;

    @Autowired
    @Qualifier("deviceDatabaseExecutor")
    private Executor databaseExecutor;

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
        String installUuid = PushPayloadCodec.decodeInstallUuid(frame);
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
                return Result.handshake(
                        PushPayloadCodec.encodeDeviceRegisterFailed(PushResultCode.TEMPORARILY_UNAVAILABLE));
            }
            log.info("Device registered and online: installUuid={}, deviceId={}", installUuid, deviceId);
            return Result.open(PushPayloadCodec.encodeDeviceRegisterSuccess(deviceId), deviceId);
        });
    }
}
