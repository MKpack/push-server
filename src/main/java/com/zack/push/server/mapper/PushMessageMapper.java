package com.zack.push.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zack.push.server.entity.PushMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface PushMessageMapper extends BaseMapper<PushMessage> {

    @Select("""
        SELECT msg_id, app_id, token, device_id, target_pkg, payload, status, created_at, delivered_at
        FROM push_message
        WHERE device_id = #{deviceId} AND status = 0
        ORDER BY msg_id ASC
        LIMIT #{limit}
    """)
    List<PushMessage> selectPendingByDeviceId(@Param("deviceId") String deviceId, @Param("limit") int limit);

    @Update("""
        UPDATE push_message
        SET status = 1, delivered_at = NOW(3)
        WHERE msg_id = #{msgId} AND device_id = #{deviceId} AND status = 0
    """)
    int markDelivered(@Param("msgId") long msgId, @Param("deviceId") String deviceId);
}
