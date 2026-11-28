package com.campus.bike.modules.dispatch.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

@Data
@TableName("demand_forecast")
public class DemandForecast {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long stationId;
    private Integer hourSlot;
    private BigDecimal avgOrders;
    private Integer peakLevel;
    private Date forecastDate;
    private Date createTime;
}
