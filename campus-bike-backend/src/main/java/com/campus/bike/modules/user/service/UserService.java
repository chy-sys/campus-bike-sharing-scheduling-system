package com.campus.bike.modules.user.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.dto.AssignCampusRequest;
import com.campus.bike.modules.user.dto.CampusAuthRequest;

public interface UserService {
    /**
     * 用户注册
     * @param phone 手机号
     * @param password 明文密码
     * @param username 用户名
     * @return true成功 false手机号已存在
     */
    boolean register(String phone, String password, String username);

    /**
     * 用户登录
     * @param phone 手机号
     * @param password 明文密码
     * @return jwt token，失败返回null
     */
    String login(String phone, String password);

    /**
     * 验证码登录（Android 学生端）
     * @param phone 手机号
     * @param verifyCode 短信验证码，开发环境固定 123456
     * @return jwt token，验证码错误或用户不存在返回 null
     */
    String loginByCode(String phone, String verifyCode);

    /**
     * 根据手机号查询用户
     * @param phone 手机号
     * @return 用户实体
     */
    User getUserByPhone(String phone);

    /**
     * 根据用户ID查询用户（刷新令牌校验用）
     */
    User getUserById(Long id);

    /**
     * 根据微信 openid 查询用户（运维小程序免密登录）
     */
    User getUserByOpenid(String openid);

    /**
     * 微信免密登录：openid 已绑定账号时直接签发 token
     * @return token，未绑定或账号禁用返回 null
     */
    String loginByOpenid(String openid);

    /**
     * 将微信 openid 绑定到已有账号
     */
    void bindOpenid(String openid, String phone);

    /**
     * 用户列表（管理员）
     */
    IPage<User> page(long pageNum, long pageSize);

    /**
     * 审核并设置用户角色（管理员）
     */
    void updateRole(Long id, Integer role);

    /**
     * 修改个人资料
     */
    void updateProfile(Long userId, String username);

    /**
     * 修改密码
     */
    void updatePassword(Long userId, String oldPassword, String newPassword);

    /**
     * 校园身份认证：按姓名 + 学号/工号 + 身份类型匹配校园人员库，
     * 成功后写入当前用户并返回最新用户信息。认证一次，不能重复修改。
     */
    User campusAuthenticate(Long userId, CampusAuthRequest request);

    /**
     * 启用/停用账号（管理员）。status：1启用 0停用；不能停用自己。
     */
    void updateStatus(Long id, Integer status, Long operatorId);

    /**
     * 管理员直接设置账号的校园身份（发账号时一并绑定身份）。
     * 三项同时为空时清除校园身份认证。
     */
    void assignCampusIdentity(Long id, AssignCampusRequest request);
}
