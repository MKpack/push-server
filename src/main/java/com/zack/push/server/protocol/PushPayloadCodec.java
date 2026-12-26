package com.zack.push.server.protocol;

import com.zack.push.server.entity.PushMessage;
import io.netty.handler.codec.CorruptedFrameException;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * 统一管理所有业务帧 Body 的编解码与长度校验，
 * 让 Processor 和 DeliveryGateway 只处理强类型业务字段，不再散落 ByteBuffer 和魔数。
 */
public final class PushPayloadCodec {
    private static final int APP_REGISTER_MIN_BODY_SIZE =
            PushFrame.REQUEST_ID_SIZE + PushFrame.APP_KEY_SIZE + PushFrame.PKG_LEN_SIZE;

    private PushPayloadCodec() {
    }

    public record AppRegisterPayload(int requestId, String appKey, String pkg) {
    }

    public static String decodeInstallUuid(PushFrame frame) {
        return decodeFixedAscii(frame.body(), PushFrame.INSTALL_UUID_SIZE, "installUuid");
    }

    public static String decodeDeviceId(PushFrame frame) {
        return decodeFixedAscii(frame.body(), PushFrame.DEVICE_ID_SIZE, "deviceId");
    }

    public static PushFrame encodeDeviceRegisterSuccess(String deviceId) {
        byte[] codeBytes = PushResultCode.OK.toBytes();
        byte[] idBytes = deviceId.getBytes(StandardCharsets.US_ASCII);
        ByteBuffer buf = ByteBuffer.allocate(codeBytes.length + idBytes.length);
        buf.put(codeBytes);
        buf.put(idBytes);
        return new PushFrame(PushFrameType.DEVICE_REGISTER_RESULT, buf.array());
    }

    public static PushFrame encodeDeviceRegisterFailed(PushResultCode code) {
        return new PushFrame(PushFrameType.DEVICE_REGISTER_RESULT, code.toBytes());
    }

    public static PushFrame encodeSessionReady() {
        return new PushFrame(PushFrameType.SESSION_READY, PushFrame.EMPTY_BODY);
    }

    public static PushFrame encodeSessionRejected(PushResultCode code) {
        return new PushFrame(PushFrameType.SESSION_REJECTED, code.toBytes());
    }

    public static void validateEmptyBody(PushFrame frame) {
        if (frame.body().length != 0) {
            throw new CorruptedFrameException(
                    "Invalid " + frame.type() + " body length: " + frame.body().length);
        }
    }

    public static PushFrame encodeHeartbeatReply() {
        return new PushFrame(PushFrameType.HEARTBEAT_REPLY, PushFrame.EMPTY_BODY);
    }

    public static PushFrame encodePushDeliver(PushMessage message) {
        byte[] pkgBytes = (message.getTargetPkg() == null ? "" : message.getTargetPkg())
                .getBytes(StandardCharsets.UTF_8);
        byte[] payloadBytes = (message.getPayload() == null ? "" : message.getPayload())
                .getBytes(StandardCharsets.UTF_8);

        ByteBuffer buf = ByteBuffer.allocate(
                PushFrame.MSG_ID_SIZE + PushFrame.PKG_LEN_SIZE + pkgBytes.length + payloadBytes.length);
        buf.putLong(message.getMsgId());
        buf.putShort((short) pkgBytes.length);
        buf.put(pkgBytes);
        buf.put(payloadBytes);
        return new PushFrame(PushFrameType.PUSH_DELIVER, buf.array());
    }

    public static long decodePushAckMsgId(PushFrame frame) {
        if (frame.body().length != PushFrame.MSG_ID_SIZE) {
            throw new CorruptedFrameException("Invalid PUSH_ACK body length: " + frame.body().length);
        }
        return ByteBuffer.wrap(frame.body()).getLong();
    }

    public static AppRegisterPayload decodeAppRegister(PushFrame frame) {
        byte[] body = frame.body();
        if (body.length < APP_REGISTER_MIN_BODY_SIZE) {
            throw new CorruptedFrameException("Invalid APP_REGISTER body length: " + body.length);
        }

        ByteBuffer buf = ByteBuffer.wrap(body);
        int requestId = buf.getInt();

        byte[] appKeyBytes = new byte[PushFrame.APP_KEY_SIZE];
        buf.get(appKeyBytes);
        String appKey = new String(appKeyBytes, StandardCharsets.US_ASCII);

        int pkgLen = buf.getShort() & 0xFFFF;
        if (pkgLen == 0 || APP_REGISTER_MIN_BODY_SIZE + pkgLen != body.length) {
            throw new CorruptedFrameException("Invalid APP_REGISTER pkgLen: " + pkgLen);
        }

        byte[] pkgBytes = new byte[pkgLen];
        buf.get(pkgBytes);
        String pkg = new String(pkgBytes, StandardCharsets.UTF_8);
        return new AppRegisterPayload(requestId, appKey, pkg);
    }

    public static PushFrame encodeAppRegisterSuccess(int requestId, String token) {
        byte[] codeBytes = PushResultCode.OK.toBytes();
        byte[] tokenBytes = token.getBytes(StandardCharsets.US_ASCII);
        ByteBuffer buf = ByteBuffer.allocate(
                PushFrame.REQUEST_ID_SIZE + codeBytes.length + tokenBytes.length);
        buf.putInt(requestId);
        buf.put(codeBytes);
        buf.put(tokenBytes);
        return new PushFrame(PushFrameType.APP_REGISTER_RESULT, buf.array());
    }

    public static PushFrame encodeAppRegisterFailed(int requestId, PushResultCode code) {
        byte[] codeBytes = code.toBytes();
        ByteBuffer buf = ByteBuffer.allocate(PushFrame.REQUEST_ID_SIZE + codeBytes.length);
        buf.putInt(requestId);
        buf.put(codeBytes);
        return new PushFrame(PushFrameType.APP_REGISTER_RESULT, buf.array());
    }

    private static String decodeFixedAscii(byte[] body, int expectedLength, String fieldName) {
        if (body.length != expectedLength) {
            throw new CorruptedFrameException("Invalid " + fieldName + " length: " + body.length);
        }
        return new String(body, StandardCharsets.US_ASCII);
    }
}
