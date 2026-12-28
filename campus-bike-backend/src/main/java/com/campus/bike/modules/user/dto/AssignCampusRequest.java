package com.campus.bike.modules.user.dto;

import lombok.Data;

/**
 * 管理员直接为账号设置校园身份（管理员发账号时一并绑定身份）。
 * 三项同时为空时表示清除校园身份认证。
 */
@Data
public class AssignCampusRequest {
    private String name;
    private String campusNo;
    private String campusType;
}
