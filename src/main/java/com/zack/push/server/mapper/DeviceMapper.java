package com.zack.push.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zack.push.server.entity.Device;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DeviceMapper extends BaseMapper<Device> {
    @Insert("""
        INSERT INTO push_device (device_id)
        VALUES (#{deviceId})
        ON DUPLICATE KEY UPDATE device_id = device_id
    """)
    void insertIfAbsent(@Param("deviceId") String deviceId);
}
