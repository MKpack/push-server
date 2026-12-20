package com.zack.push.server.service;

import com.zack.push.server.entity.Device;
import com.zack.push.server.mapper.DeviceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class DeviceService {
    @Autowired
    private DeviceMapper deviceMapper;

    // 通过安装凭证去注册设备
    public String registerDevice(String installUuid) {
        if (installUuid == null || installUuid.length() != 36) {
            throw new IllegalArgumentException("invalid installUuid");
        }

        // 看设备是否存在，存在则返回旧的
        Device existing = deviceMapper.selectByInstallUuid(installUuid);
        if (existing != null) {
            return existing.getDeviceId();
        }

        // 不存在创建新的，然后返回
        String newDeviceId = UUID.randomUUID().toString();
        try {
            deviceMapper.insertDevice(newDeviceId, installUuid);
            return newDeviceId;
        } catch (DuplicateKeyException e) {
            Device raced = deviceMapper.selectByInstallUuid(installUuid);
            if (raced == null) {
                throw e;
            }
            return raced.getDeviceId();
        }
    }

    public boolean isRegistered(String deviceId) {
        return deviceMapper.selectById(deviceId) != null;
    }
}
