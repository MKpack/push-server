package com.zack.push.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zack.push.server.entity.PushApp;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PushAppMapper extends BaseMapper<PushApp> {

    @Select("SELECT app_id, app_key, app_secret_hash, pkg, app_name, status, created_at FROM push_app WHERE app_key = #{appKey}")
    PushApp selectByAppKey(@Param("appKey") String appKey);

    @Select("SELECT app_id, app_key, app_secret_hash, pkg, app_name, status, created_at FROM push_app WHERE pkg = #{pkg}")
    PushApp selectByPkg(@Param("pkg") String pkg);
}
