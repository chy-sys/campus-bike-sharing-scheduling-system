package com.campus.bike.modules.stat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bike.modules.stat.entity.StaffOnlineLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface StaffOnlineLogMapper extends BaseMapper<StaffOnlineLog> {

    /** 确保今日已有埋点记录（无则插入，有则忽略） */
    @Insert("INSERT IGNORE INTO staff_online_log (user_id, online_date, last_active_time, online_seconds) "
            + "VALUES (#{userId}, CURDATE(), NOW(), 0)")
    int ensureToday(@Param("userId") Long userId);

    /** 心跳：把距上次活跃的时间累加到在线秒数，并刷新活跃时间 */
    @Update("UPDATE staff_online_log SET "
            + "online_seconds = online_seconds + GREATEST(0, TIMESTAMPDIFF(SECOND, last_active_time, NOW())), "
            + "last_active_time = NOW() "
            + "WHERE user_id = #{userId} AND online_date = CURDATE()")
    int touch(@Param("userId") Long userId);

    /** 今日累计在线秒数 */
    @Select("SELECT COALESCE(SUM(online_seconds), 0) FROM staff_online_log "
            + "WHERE user_id = #{userId} AND online_date = CURDATE()")
    long todaySeconds(@Param("userId") Long userId);
}
