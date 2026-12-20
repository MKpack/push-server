package com.zack.push.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zack.push.server.entity.Device;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DeviceMapper extends BaseMapper<Device> {

    @Select("SELECT device_id, install_uuid, created_at FROM push_device WHERE install_uuid = #{installUuid}")
    Device selectByInstallUuid(@Param("installUuid") String installUuid);

    @Insert("INSERT INTO push_device (device_id, install_uuid) VALUES (#{deviceId}, #{installUuid})")
    int insertDevice(@Param("deviceId") String deviceId, @Param("installUuid") String installUuid);
}
