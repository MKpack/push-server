package com.zack.push.server.netty.dispatch.processor;

import com.zack.push.server.common.BusinessException;
import com.zack.push.server.netty.dispatch.FrameProcessor;
import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;
import com.zack.push.server.protocol.PushPayloadCodec;
import com.zack.push.server.protocol.PushResultCode;
import com.zack.push.server.service.TokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Component
public class AppRegisterProcessor implements FrameProcessor {
    private static final Logger log = LoggerFactory.getLogger(AppRegisterProcessor.class);

    @Autowired
    private TokenService tokenService;

    @Autowired
    @Qualifier("deviceDatabaseExecutor")
    private Executor databaseExecutor;

    @Override
    public PushFrameType supportType() {
        return PushFrameType.APP_REGISTER;
    }

    @Override
    public Phase phase() {
        return Phase.ONLINE;
    }

    @Override
    public CompletionStage<Result> process(PushFrame frame, DeviceSession deviceSession) {
        PushPayloadCodec.AppRegisterPayload req = PushPayloadCodec.decodeAppRegister(frame);
        String deviceId = deviceSession.getDeviceId();
        log.info("Processing APP_REGISTER: requestId={}, deviceId={}, appKey={}, pkg={}",
                req.requestId(), deviceId, req.appKey(), req.pkg());

        CompletableFuture<String> registration;
        try {
            registration = CompletableFuture.supplyAsync(
                    () -> tokenService.registerAppToken(deviceId, req.appKey(), req.pkg()), databaseExecutor);
        } catch (RejectedExecutionException e) {
            registration = CompletableFuture.failedFuture(e);
        }

        return registration.handle((token, error) -> {
            if (error != null) {
                Throwable cause = (error instanceof CompletionException && error.getCause() != null)
                        ? error.getCause()
                        : error;
                if (cause instanceof BusinessException) {
                    log.warn("App registration rejected: requestId={}, deviceId={}, pkg={}, reason={}",
                            req.requestId(), deviceId, req.pkg(), cause.getMessage());
                    return Result.reply(
                            PushPayloadCodec.encodeAppRegisterFailed(req.requestId(), PushResultCode.APP_AUTH_FAILED));
                }
                log.warn("App registration failed: requestId={}, deviceId={}, pkg={}",
                        req.requestId(), deviceId, req.pkg(), cause);
                return Result.reply(
                        PushPayloadCodec.encodeAppRegisterFailed(
                                req.requestId(), PushResultCode.TEMPORARILY_UNAVAILABLE));
            }
            log.info("App registered successfully: requestId={}, deviceId={}, pkg={}, token={}",
                    req.requestId(), deviceId, req.pkg(), token);
            return Result.reply(PushPayloadCodec.encodeAppRegisterSuccess(req.requestId(), token));
        });
    }
}
