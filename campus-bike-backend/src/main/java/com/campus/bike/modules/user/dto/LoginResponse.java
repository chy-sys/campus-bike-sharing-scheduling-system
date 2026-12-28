package com.campus.bike.modules.user.dto;

import lombok.Data;

import java.util.Date;

@Data
public class LoginResponse {
    private String token;
    /** 刷新令牌：access token 过期后用 /auth/refresh 换取新令牌 */
    private String refreshToken;
    private Long userId;
    private String userName;
    private String phone;
    /** 角色：0普通用户 1运维人员 2管理员 */
    private Integer role;
    /** 校园身份认证状态：UNVERIFIED / VERIFIED */
    private String campusAuthStatus;
    /** 校园身份类型：STUDENT / TEACHER */
    private String campusType;
    /** 脱敏后的学号/工号 */
    private String campusNoMasked;
    /** 认证时匹配到的真实姓名 */
    private String campusName;
    /** 认证通过时间 */
    private Date campusVerifiedAt;

    public LoginResponse(String token, Long userId, String userName, String phone, Integer role) {
        this.token = token;
        this.userId = userId;
        this.userName = userName;
        this.phone = phone;
        this.role = role;
    }
}
