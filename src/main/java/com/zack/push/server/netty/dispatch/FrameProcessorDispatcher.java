package com.zack.push.server.netty.dispatch;

import com.zack.push.server.protocol.PushFrameType;
import io.netty.handler.codec.CorruptedFrameException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;

@Component
public class FrameProcessorDispatcher {
    private final EnumMap<PushFrameType, FrameProcessor> processors = new EnumMap<>(PushFrameType.class);

    public FrameProcessorDispatcher(List<FrameProcessor> processors) {
        for (FrameProcessor processor : processors) {
            PushFrameType type = processor.supportType();
            if (this.processors.putIfAbsent(type, processor) != null) {
                throw new IllegalStateException("duplicate frame processor for " + type);
            }
        }
    }

    public FrameProcessor get(PushFrameType type) {
        FrameProcessor processor = processors.get(type);
        if (processor == null) {
            throw new CorruptedFrameException("unsupported inbound type: " + type);
        }
        return processor;
    }
}
