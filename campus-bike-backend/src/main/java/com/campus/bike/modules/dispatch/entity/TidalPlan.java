package com.campus.bike.modules.dispatch.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("tidal_plan")
public class TidalPlan {
    public static final int STATUS_PENDING = 0;
    public static final int STATUS_EXECUTED = 1;
    public static final int STATUS_CANCELLED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String planName;
    private String timeWindow;
    private Long fromStationId;
    private Long toStationId;
    private Integer bikeCount;
    private Integer status;
    private Date createTime;
    private Date updateTime;
}
