package com.campus.bike.modules.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 校园人员信息表（演示环境为模拟数据）。
 * 校园身份认证时按 姓名 + 学号/工号 + 身份类型 与人员状态匹配。
 */
@Data
@TableName("campus_person")
public class CampusPerson {
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 姓名 */
    private String name;
    /** 学号或工号 */
    private String campusNo;
    /** 身份类型：STUDENT 学生 / TEACHER 教职工 */
    private String campusType;
    /** 是否有效：1有效 0失效 */
    private Integer enabled;
    private Date createTime;
    private Date updateTime;
}
