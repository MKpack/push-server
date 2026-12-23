package com.zack.push.server.service;

import com.zack.push.server.common.BusinessException;
import com.zack.push.server.common.ErrorCode;
import com.zack.push.server.entity.PushApp;
import com.zack.push.server.mapper.PushAppMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

@Service
public class AppService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    @Autowired
    private PushAppMapper pushAppMapper;

    public record CreatedApp(long appId, String appKey, String appSecret, String pkg, String appName) {
    }

    /**
     * 创建接入推送的应用，返回明文 appSecret（仅创建时返回一次，库内仅存加盐哈希）。
     */
    public CreatedApp createApp(String pkg, String appName) {
        if (pkg == null || pkg.isBlank() || pkg.length() > 255) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "invalid pkg");
        }
        if (pushAppMapper.selectByPkg(pkg) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "pkg already exists: " + pkg);
        }

        String appKey = randomHex(16);       // 128-bit hex (32 chars)
        String appSecret = randomHex(24);    // 192-bit hex (48 chars)
        String salt = randomHex(16);
        String secretHash = salt + ":" + sha256Hex(salt, appSecret);

        PushApp app = new PushApp();
        app.setAppKey(appKey);
        app.setAppSecretHash(secretHash);
        app.setPkg(pkg);
        app.setAppName(appName == null ? "" : appName);
        app.setStatus(PushApp.STATUS_ENABLED);
        pushAppMapper.insert(app);

        return new CreatedApp(app.getAppId(), appKey, appSecret, pkg, app.getAppName());
    }

    /**
     * 设备侧 APP_REGISTER 校验：appKey 存在、已启用且与包名匹配。
     */
    public PushApp verifyAppForRegister(String appKey, String pkg) {
        if (appKey == null || appKey.length() != 32 || pkg == null || pkg.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "invalid appKey or pkg");
        }
        PushApp app = pushAppMapper.selectByAppKey(appKey);
        if (app == null || !Integer.valueOf(PushApp.STATUS_ENABLED).equals(app.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "app not found or disabled");
        }
        if (!pkg.equals(app.getPkg())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "appKey and pkg mismatch");
        }
        return app;
    }

    /**
     * 业务后台对外推送鉴权：校验 appKey + appSecret。
     */
    public PushApp verifyAppForPush(String appKey, String appSecret) {
        if (appKey == null || appKey.length() != 32 || appSecret == null || appSecret.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "invalid appKey or appSecret");
        }
        PushApp app = pushAppMapper.selectByAppKey(appKey);
        if (app == null || !Integer.valueOf(PushApp.STATUS_ENABLED).equals(app.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "app not found or disabled");
        }
        if (!verifySecret(app.getAppSecretHash(), appSecret)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "invalid appSecret");
        }
        return app;
    }

    public PushApp findById(long appId) {
        return pushAppMapper.selectById(appId);
    }

    private static String randomHex(int numBytes) {
        byte[] bytes = new byte[numBytes];
        SECURE_RANDOM.nextBytes(bytes);
        return HEX.formatHex(bytes);
    }

    private static boolean verifySecret(String storedHash, String rawSecret) {
        if (storedHash == null) {
            return false;
        }
        int idx = storedHash.indexOf(':');
        if (idx <= 0) {
            return false;
        }
        String salt = storedHash.substring(0, idx);
        String expected = storedHash.substring(idx + 1);
        String actual = sha256Hex(salt, rawSecret);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                actual.getBytes(StandardCharsets.US_ASCII));
    }

    private static String sha256Hex(String salt, String rawSecret) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt.getBytes(StandardCharsets.UTF_8));
            md.update((byte) ':');
            md.update(rawSecret.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
