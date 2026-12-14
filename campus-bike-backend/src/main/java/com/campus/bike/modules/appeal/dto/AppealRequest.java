package com.campus.bike.modules.appeal.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
public class AppealRequest {
    /** 原因类型：1计费异常 2关锁异常 3围栏误判 4车辆故障 5其他 */
    @NotNull(message = "请选择申诉原因类型")
    private Integer reasonType;

    @NotBlank(message = "申诉理由不能为空")
    private String reason;

    /** 附件图片路径（最多一张，可选） */
    private String image;
}
