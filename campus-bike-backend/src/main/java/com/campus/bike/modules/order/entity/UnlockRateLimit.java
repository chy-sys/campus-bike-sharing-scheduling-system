package com.campus.bike.modules.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 开锁频控记录：以用户为粒度记录最近一次开锁时间，用于 60 秒防连点。
 */
@Data
@TableName("unlock_rate_limit")
public class UnlockRateLimit {

    @TableId(type = IdType.INPUT)
    private Long userId;
    private Date lastUnlockTime;
    private Date updateTime;
}
