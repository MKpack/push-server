package com.zack.push.server.netty.dispatch;

import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;

import java.util.concurrent.CompletionStage;

public interface FrameProcessor {

    /**
     * 阶段：1 握手
     *      2 上线
     */
    enum Phase {
        HANDSHAKE,
        ONLINE
    }

    record Result(PushFrame response, boolean openSession, String openDeviceId) {
        public static Result handshake(PushFrame response) {
            return new Result(response, false, null);
        }

        public static Result reply(PushFrame response) {
            return new Result(response, false, null);
        }

        public static Result open(PushFrame response, String deviceId) {
            return new Result(response, true, deviceId);
        }
    }

    PushFrameType supportType();

    Phase phase();

    CompletionStage<Result> process(PushFrame frame, DeviceSession deviceSession);
}
