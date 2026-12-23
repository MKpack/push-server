package com.zack.push.server.controller;

import com.zack.push.server.common.ApiResponse;
import com.zack.push.server.service.AppService;
import com.zack.push.server.service.PushMessageService;
import com.zack.push.server.service.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TestMessageController {
    @Autowired
    private AppService appService;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private PushMessageService pushMessageService;

    public record CreateAppRequest(String pkg, String appName) {
    }

    public record RegisterTokenRequest(String deviceId, String appKey, String pkg) {
    }

    public record PushRequest(String appKey, String appSecret, String token, String payload) {
    }

    @PostMapping("/app/create")
    public ApiResponse<AppService.CreatedApp> createApp(@RequestBody CreateAppRequest request) {
        return ApiResponse.ok(appService.createApp(request.pkg(), request.appName()));
    }

    @PostMapping("/token/register")
    public ApiResponse<String> registerToken(@RequestBody RegisterTokenRequest request) {
        String token = tokenService.registerAppToken(request.deviceId(), request.appKey(), request.pkg());
        return ApiResponse.ok(token);
    }

    @PostMapping("/push/send")
    public ApiResponse<Long> send(@RequestBody PushRequest request) {
        long msgId = pushMessageService.sendByToken(
                request.appKey(), request.appSecret(), request.token(), request.payload());
        return ApiResponse.ok(msgId);
    }
}
