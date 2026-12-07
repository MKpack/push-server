package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import com.zack.push.server.service.DeviceService;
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
    private static final int DEVICE_NOT_REGISTERED = 1001;
    private static final int TEMPORARILY_UNAVAILABLE = 2001;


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
        String deviceId = new String(frame.body(), StandardCharsets.US_ASCII);

        CompletableFuture<Boolean> lookup;
        try {
            lookup = CompletableFuture.supplyAsync(
                    () -> deviceService.isRegistered(deviceId), databaseExecutor);
        } catch (RejectedExecutionException e) {
            lookup = CompletableFuture.failedFuture(e);
        }
        return lookup.handle((registered, error) -> {
            if (error != null) {
                log.warn("Device lookup failed during session open", error);
                return rejected(TEMPORARILY_UNAVAILABLE);
            }
            if (!registered) {
                return rejected(TEMPORARILY_UNAVAILABLE);
            }
            return new Result(new PushFrame(PushFrameType.SESSION_READY, new byte[0]), true);
        });
    }

    private static Result rejected(int code) {
        byte[] body = {(byte) (code >>> 8), (byte) code};
        return new Result(new PushFrame(PushFrameType.SESSION_REJECTED, body), false);
    }
}
