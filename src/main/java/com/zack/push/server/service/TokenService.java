package com.zack.push.server.service;

import com.zack.push.server.common.BusinessException;
import com.zack.push.server.common.ErrorCode;
import com.zack.push.server.entity.PushApp;
import com.zack.push.server.entity.PushToken;
import com.zack.push.server.mapper.PushTokenMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.HexFormat;

@Service
public class TokenService {
    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    @Autowired
    private PushTokenMapper pushTokenMapper;
    @Autowired
    private AppService appService;
    @Autowired
    private DeviceService deviceService;

    /**
     * 幂等签发/恢复应用推送 Token：
     * 同一设备上的同一应用始终复用同一个 Token（卸载后重装自动恢复 ACTIVE）。
     */
    public String registerAppToken(String deviceId, String appKey, String pkg) {
        if (deviceId == null || deviceId.length() != 36 || !deviceService.isRegistered(deviceId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "device not registered: " + deviceId);
        }
        PushApp app = appService.verifyAppForRegister(appKey, pkg);

        PushToken existing = pushTokenMapper.selectByAppAndDevice(app.getAppId(), deviceId);
        if (existing != null) {
            if (!Integer.valueOf(PushToken.STATUS_ACTIVE).equals(existing.getStatus())) {
                pushTokenMapper.updateStatus(existing.getToken(), PushToken.STATUS_ACTIVE);
                log.info("Reactivated push token: appId={}, deviceId={}, token={}",
                        app.getAppId(), deviceId, existing.getToken());
            }
            return existing.getToken();
        }

        String newToken = generate128BitToken();
        try {
            pushTokenMapper.insertToken(newToken, app.getAppId(), deviceId);
            log.info("Issued new push token: appId={}, deviceId={}, token={}",
                    app.getAppId(), deviceId, newToken);
            return newToken;
        } catch (DuplicateKeyException e) {
            PushToken raced = pushTokenMapper.selectByAppAndDevice(app.getAppId(), deviceId);
            if (raced == null) {
                throw e;
            }
            return raced.getToken();
        }
    }

    /**
     * App 卸载时将对应 Token 置为失效（停止投递，但保留映射供同设备重装恢复）。
     */
    public void deactivateToken(String deviceId, String appKey, String pkg) {
        PushApp app = appService.verifyAppForRegister(appKey, pkg);
        PushToken existing = pushTokenMapper.selectByAppAndDevice(app.getAppId(), deviceId);
        if (existing != null && Integer.valueOf(PushToken.STATUS_ACTIVE).equals(existing.getStatus())) {
            pushTokenMapper.updateStatus(existing.getToken(), PushToken.STATUS_INACTIVE);
            log.info("Deactivated push token: appId={}, deviceId={}, token={}",
                    app.getAppId(), deviceId, existing.getToken());
        }
    }

    /**
     * 按 Token 查询有效记录并校验归属应用。
     */
    public PushToken requireActiveTokenForApp(String token, long expectedAppId) {
        if (token == null || token.length() != 32) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "invalid token");
        }
        PushToken pushToken = pushTokenMapper.selectById(token);
        if (pushToken == null || !Integer.valueOf(PushToken.STATUS_ACTIVE).equals(pushToken.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "token not found or inactive");
        }
        if (!Long.valueOf(expectedAppId).equals(pushToken.getAppId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "token does not belong to app");
        }
        return pushToken;
    }

    private static String generate128BitToken() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return HEX.formatHex(bytes);
    }
}
