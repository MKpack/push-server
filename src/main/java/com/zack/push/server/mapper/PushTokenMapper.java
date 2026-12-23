package com.zack.push.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zack.push.server.entity.PushToken;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PushTokenMapper extends BaseMapper<PushToken> {

    @Select("SELECT token, app_id, device_id, status, created_at, updated_at FROM push_token WHERE app_id = #{appId} AND device_id = #{deviceId}")
    PushToken selectByAppAndDevice(@Param("appId") long appId, @Param("deviceId") String deviceId);

    @Insert("INSERT INTO push_token (token, app_id, device_id, status) VALUES (#{token}, #{appId}, #{deviceId}, 1)")
    int insertToken(@Param("token") String token, @Param("appId") long appId, @Param("deviceId") String deviceId);

    @Update("UPDATE push_token SET status = #{status} WHERE token = #{token}")
    int updateStatus(@Param("token") String token, @Param("status") int status);
}
