package com.campus.bike.modules.appeal.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class HandleAppealRequest {
    /** 裁决类型：1驳回 2退全款 3退部分 */
    public static final int DECISION_REJECT = 1;
    public static final int DECISION_FULL = 2;
    public static final int DECISION_PARTIAL = 3;

    /** 裁决类型，见 DECISION_* 常量；兼容旧参数 approve(true=退全款, false=驳回) */
    private Integer decision;
    /** 兼容旧字段 */
    private Boolean approve;
    /** 部分退款时的退款金额 */
    private BigDecimal refundAmount;
    /** 处理说明 */
    private String handleResult;
}
