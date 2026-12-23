package com.zack.push.server.service;

import com.zack.push.server.common.BusinessException;
import com.zack.push.server.common.ErrorCode;
import com.zack.push.server.entity.PushApp;
import com.zack.push.server.entity.PushMessage;
import com.zack.push.server.entity.PushToken;
import com.zack.push.server.mapper.PushMessageMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class PushMessageService {
    private static final Logger log = LoggerFactory.getLogger(PushMessageService.class);
    private static final int DEFAULT_PENDING_BATCH_SIZE = 100;
    private static final int MAX_PAYLOAD_BYTES = 60 * 1024;

    @Autowired
    private PushMessageMapper pushMessageMapper;
    @Autowired
    private AppService appService;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private PushDeliveryGateway deliveryGateway;

    /**
     * 对外统一推送入口（只认 Token）：
     * 1. 校验 appKey + appSecret
     * 2. 用 token 映射出 deviceId 与 targetPkg，并校验 token 有效且归属该应用
     * 3. 先落库标记为 PENDING，再通知 Netty 层若在线则排入发送队列
     */
    public long sendByToken(String appKey, String appSecret, String token, String payload) {
        PushApp app = appService.verifyAppForPush(appKey, appSecret);
        PushToken pushToken = tokenService.requireActiveTokenForApp(token, app.getAppId());

        String safePayload = payload == null ? "" : payload;
        if (safePayload.getBytes(StandardCharsets.UTF_8).length > MAX_PAYLOAD_BYTES) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "payload too large");
        }

        PushMessage message = new PushMessage();
        message.setAppId(app.getAppId());
        message.setToken(pushToken.getToken());
        message.setDeviceId(pushToken.getDeviceId());
        message.setTargetPkg(app.getPkg());
        message.setPayload(safePayload);
        message.setStatus(PushMessage.STATUS_PENDING);

        // 先写库再通知 Netty，避免“上线查库 vs 新消息写入”的竞态漏推
        pushMessageMapper.insert(message);
        log.info("Persisted pending push message: msgId={}, appId={}, token={}, deviceId={}, targetPkg={}",
                message.getMsgId(), app.getAppId(), pushToken.getToken(), pushToken.getDeviceId(), app.getPkg());

        deliveryGateway.enqueueIfOnline(message);
        return message.getMsgId();
    }

    /**
     * 设备上线后查询该设备所有未发送消息，按 msg_id 升序返回。
     */
    public List<PushMessage> findPendingMessages(String deviceId) {
        return pushMessageMapper.selectPendingByDeviceId(deviceId, DEFAULT_PENDING_BATCH_SIZE);
    }

    /**
     * 收到客户端 PUSH_ACK 后将消息标记为已发送（DELIVERED）。
     */
    public boolean markDelivered(String deviceId, long msgId) {
        int updated = pushMessageMapper.markDelivered(msgId, deviceId);
        if (updated > 0) {
            log.info("Marked push message delivered: msgId={}, deviceId={}", msgId, deviceId);
            return true;
        }
        log.debug("Push message already delivered or not found: msgId={}, deviceId={}", msgId, deviceId);
        return false;
    }
}
