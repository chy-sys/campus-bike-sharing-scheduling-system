package com.campus.bike.modules.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Date;

@Data
@TableName("no_parking_zone")
public class NoParkingZone {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private Integer radius;
    @TableField("fine_amount")
    private BigDecimal fineAmount;
    private Integer enabled;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
