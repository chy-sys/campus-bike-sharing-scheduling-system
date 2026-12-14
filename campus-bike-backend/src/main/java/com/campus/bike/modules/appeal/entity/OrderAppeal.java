package com.campus.bike.modules.appeal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

@Data
@TableName("order_appeal")
public class OrderAppeal {
    public static final int STATUS_PENDING = 0;
    public static final int STATUS_APPROVED = 1;
    public static final int STATUS_REJECTED = 2;

    /** 原因类型枚举：便于统计原因分布 */
    public static final int REASON_BILLING = 1;    // 计费异常
    public static final int REASON_LOCK = 2;       // 关锁异常
    public static final int REASON_FENCE = 3;      // 围栏误判
    public static final int REASON_FAULT = 4;      // 车辆故障
    public static final int REASON_OTHER = 5;      // 其他

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long userId;
    /** 原因类型，见 REASON_* 常量 */
    private Integer reasonType;
    private String reason;
    /** 附件图片路径（最多一张） */
    private String image;
    private Integer status;
    /** 实际退款金额，驳回时为 0 */
    private BigDecimal refundAmount;
    private String handleResult;
    private Long handlerId;
    private Date createTime;
    private Date updateTime;
}
