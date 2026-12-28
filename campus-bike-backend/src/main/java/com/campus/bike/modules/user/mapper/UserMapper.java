package com.campus.bike.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bike.modules.user.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 合并原三个服务各自复制的 UserMapper，全局唯一
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    /**
     * 绑定校园身份：仅当尚未认证时写入，防止同一账号被并发重复认证覆盖。
     */
    @Update("UPDATE sys_user SET campus_auth_status = #{authStatus}, campus_type = #{campusType}, "
            + "campus_no = #{campusNo}, campus_name = #{campusName}, "
            + "campus_verified_at = #{verifiedAt}, update_time = NOW() "
            + "WHERE id = #{id} AND (campus_auth_status IS NULL OR campus_auth_status = 'UNVERIFIED')")
    int bindCampusIdentity(@Param("id") Long id,
                           @Param("authStatus") String authStatus,
                           @Param("campusType") String campusType,
                           @Param("campusNo") String campusNo,
                           @Param("campusName") String campusName,
                           @Param("verifiedAt") Date verifiedAt);

    /**
     * 清除校园身份认证（管理员操作）。
     */
    @Update("UPDATE sys_user SET campus_auth_status = 'UNVERIFIED', campus_type = NULL, "
            + "campus_no = NULL, campus_name = NULL, campus_verified_at = NULL, update_time = NOW() "
            + "WHERE id = #{id}")
    int clearCampusIdentity(@Param("id") Long id);

    /**
     * 更新运维当前定位（心跳上报），供就近派单与运维分布展示。
     */
    @Update("UPDATE sys_user SET longitude = #{longitude}, latitude = #{latitude}, update_time = NOW() "
            + "WHERE id = #{id}")
    int updateLocation(@Param("id") Long id,
                       @Param("longitude") BigDecimal longitude,
                       @Param("latitude") BigDecimal latitude);
}
