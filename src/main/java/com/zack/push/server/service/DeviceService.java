package com.zack.push.server.service;

import com.zack.push.server.mapper.DeviceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DeviceService {
    @Autowired
    private DeviceMapper deviceMapper;

    public void registerDevice(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) {
            throw new IllegalArgumentException("deviceId is empty");
        }
        deviceMapper.insertIfAbsent(deviceId);
    }

    public boolean isRegistered(String deviceId) {
        return deviceMapper.selectById(deviceId) != null;
    }
}
