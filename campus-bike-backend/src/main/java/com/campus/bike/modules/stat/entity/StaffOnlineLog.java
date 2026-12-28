package com.campus.bike.modules.stat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 运维人员在线时长埋点：每人每天一条，心跳时累加在线秒数。
 */
@Data
@TableName("staff_online_log")
public class StaffOnlineLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Date onlineDate;
    private Date lastActiveTime;
    private Integer onlineSeconds;
    private Date updateTime;
}
