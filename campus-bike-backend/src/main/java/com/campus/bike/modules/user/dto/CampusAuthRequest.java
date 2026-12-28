package com.campus.bike.modules.user.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * 校园身份认证请求：姓名 + 学号/工号 + 身份类型。
 */
@Data
public class CampusAuthRequest {

    @NotBlank(message = "姓名不能为空")
    @Size(min = 2, max = 50, message = "姓名长度需为2-50位")
    private String name;

    @NotBlank(message = "学号/工号不能为空")
    @Size(min = 4, max = 32, message = "学号/工号长度需为4-32位")
    private String campusNo;

    @NotBlank(message = "身份类型不能为空")
    @Pattern(regexp = "STUDENT|TEACHER", message = "身份类型仅支持学生或教职工")
    private String campusType;
}
