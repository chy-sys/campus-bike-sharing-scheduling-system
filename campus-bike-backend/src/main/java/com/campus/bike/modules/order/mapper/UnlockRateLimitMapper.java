package com.campus.bike.modules.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bike.modules.order.entity.UnlockRateLimit;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UnlockRateLimitMapper extends BaseMapper<UnlockRateLimit> {

    /**
     * 距上次开锁已超过 60 秒才更新为当前时间，返回 1 表示放行。
     */
    @Update("UPDATE unlock_rate_limit SET last_unlock_time = NOW() "
            + "WHERE user_id = #{userId} AND last_unlock_time < (NOW() - INTERVAL 60 SECOND)")
    int tryUpdate(@Param("userId") Long userId);

    /**
     * 首次开锁插入记录（主键冲突时忽略），返回 1 表示放行。
     */
    @Insert("INSERT IGNORE INTO unlock_rate_limit (user_id, last_unlock_time) VALUES (#{userId}, NOW())")
    int tryInsert(@Param("userId") Long userId);
}
