package com.zack.push.server.netty.dispatch;

import com.zack.push.server.netty.session.DeviceSession;
import com.zack.push.server.protocol.PushFrame;
import com.zack.push.server.protocol.PushFrameType;

public interface FrameProcessor {

    enum Phase {
        HANDSHAKE,
        ONLINE
    }

    PushFrameType supportType();

    Phase phase();

    void process(PushFrame frame, DeviceSession deviceSession);
}
