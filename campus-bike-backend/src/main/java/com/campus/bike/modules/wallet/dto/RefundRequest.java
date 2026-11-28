package com.campus.bike.modules.wallet.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class RefundRequest {
    @NotNull(message = "订单ID不能为空")
    private Long orderId;
    @NotNull(message = "退款金额不能为空")
    @DecimalMin(value = "0.01", message = "退款金额必须大于0")
    private BigDecimal amount;
    private String reason;
}
