package com.campus.bike.modules.appeal.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class AppealRequest {
    @NotBlank(message = "申诉理由不能为空")
    private String reason;
}
