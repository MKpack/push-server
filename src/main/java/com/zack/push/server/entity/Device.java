package com.zack.push.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("push_device")
public class Device {
    @TableId(value = "device_id", type = IdType.INPUT)
    private String deviceId;

    @TableField("install_uuid")
    private String installUuid;

    @TableField
    private LocalDateTime createdAt;

    public void setInstallUuid(String installUuid) {
        this.installUuid = installUuid;
    }

    public String getInstallUuid() {
        return installUuid;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
