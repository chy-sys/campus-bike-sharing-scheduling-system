package com.campus.bike.modules.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 合并原 user/core/dispatch 三份 User 实体（同表 sys_user），字段取并集
 */
@Data
@TableName("sys_user")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String phone;
    private Date createTime;
    private Date updateTime;
    private String password;
    private Integer status;
    private Integer role;
    /** 虚拟账户余额（元），骑行结束后自动扣费 */
    private BigDecimal balance;
    /** 微信 openid：运维小程序授权登录后绑定，用于免密登录 */
    private String openid;

    /** 校园身份认证状态：UNVERIFIED / VERIFIED */
    private String campusAuthStatus;
    /** 校园身份类型：STUDENT 学生 / TEACHER 教职工 */
    private String campusType;
    /** 学号或工号，仅在服务端保存，接口不返回明文 */
    @JsonIgnore
    private String campusNo;
    /** 认证时匹配到的真实姓名 */
    private String campusName;
    /** 校园身份认证通过时间 */
    private Date campusVerifiedAt;

    /** 运维当前定位经度（心跳上报，供就近派单） */
    private BigDecimal longitude;
    /** 运维当前定位纬度（心跳上报，供就近派单） */
    private BigDecimal latitude;
    /** 运维技能标签：逗号分隔的故障类型（1刹车 2轮胎 3链条 4电量 5其他），空表示全能 */
    private String skillTags;

    /** 返回脱敏后的学号/工号，供列表与个人资料展示 */
    public String getCampusNoMasked() {
        if (campusNo == null || campusNo.isEmpty()) {
            return null;
        }
        if (campusNo.length() <= 4) {
            return campusNo.charAt(0) + "****";
        }
        return campusNo.charAt(0) + "****" + campusNo.charAt(campusNo.length() - 1);
    }
}
