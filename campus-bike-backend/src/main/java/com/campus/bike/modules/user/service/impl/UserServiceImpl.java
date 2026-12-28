package com.campus.bike.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.user.dto.CampusAuthRequest;
import com.campus.bike.modules.user.entity.CampusPerson;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.mapper.CampusPersonMapper;
import com.campus.bike.modules.user.mapper.UserMapper;
import com.campus.bike.modules.user.service.UserService;
import com.campus.bike.common.utils.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CampusPersonMapper campusPersonMapper;

    @Override
    public boolean register(String phone, String password, String username) {
        // 检查手机号是否已存在
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, phone);
        if (userMapper.selectCount(wrapper) > 0) {
            return false;
        }

        User user = new User();
        user.setPhone(phone);
        user.setPassword(passwordEncoder.encode(password));
        user.setUsername(username);
        user.setStatus(1);
        // 注册默认是普通用户，运维/管理员由后台审核提升
        user.setRole(Constants.ROLE_USER);
        // 新注册账号默认未认证校园身份，需完成一次校园身份认证后方可骑行
        user.setCampusAuthStatus(Constants.CAMPUS_AUTH_UNVERIFIED);
        user.setCreateTime(new Date());
        user.setUpdateTime(new Date());
        return userMapper.insert(user) > 0;
    }

    @Override
    public String login(String phone, String password) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, phone);
        User user = userMapper.selectOne(wrapper);
        if (user == null || user.getStatus() == 0) {
            return null;
        }
        // 验证密码
        if (!passwordEncoder.matches(password, user.getPassword())) {
            return null;
        }
        // 生成 Token（携带角色）
        Integer role = user.getRole() == null ? Constants.ROLE_USER : user.getRole();
        return jwtUtil.generateToken(user.getId(), user.getPhone(), role);
    }

    @Override
    public String loginByCode(String phone, String verifyCode) {
        // 开发阶段：验证码固定为 "123456"，后续接入短信网关后改为校验缓存中的随机码
        if (phone == null || !"123456".equals(verifyCode)) {
            return null;
        }
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, phone);
        User user = userMapper.selectOne(wrapper);
        if (user == null || Integer.valueOf(0).equals(user.getStatus())) {
            return null;
        }
        Integer role = user.getRole() == null ? Constants.ROLE_USER : user.getRole();
        return jwtUtil.generateToken(user.getId(), user.getPhone(), role);
    }

    @Override
    public User getUserByPhone(String phone) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getPhone, phone);
        return userMapper.selectOne(wrapper);
    }

    @Override
    public User getUserByOpenid(String openid) {
        if (openid == null || openid.isEmpty()) {
            return null;
        }
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getOpenid, openid);
        return userMapper.selectOne(wrapper);
    }

    @Override
    public String loginByOpenid(String openid) {
        User user = getUserByOpenid(openid);
        if (user == null || Integer.valueOf(0).equals(user.getStatus())) {
            return null;
        }
        Integer role = user.getRole() == null ? Constants.ROLE_USER : user.getRole();
        return jwtUtil.generateToken(user.getId(), user.getPhone(), role);
    }

    @Override
    public void bindOpenid(String openid, String phone) {
        User user = getUserByPhone(phone);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        User exist = getUserByOpenid(openid);
        if (exist != null && !exist.getId().equals(user.getId())) {
            throw new BizException("该微信已绑定其他账号");
        }
        User update = new User();
        update.setId(user.getId());
        update.setOpenid(openid);
        update.setUpdateTime(new Date());
        userMapper.updateById(update);
    }

    @Override
    public IPage<User> page(long pageNum, long pageSize) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(User::getId);
        IPage<User> page = userMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        // 不返回密码
        page.getRecords().forEach(user -> user.setPassword(null));
        return page;
    }

    @Override
    public void updateRole(Long id, Integer role) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (role == null || role < Constants.ROLE_USER || role > Constants.ROLE_ADMIN) {
            throw new BizException("角色取值非法");
        }
        User update = new User();
        update.setId(id);
        update.setRole(role);
        update.setUpdateTime(new Date());
        userMapper.updateById(update);
    }

    @Override
    public void updateProfile(Long userId, String username) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        User update = new User();
        update.setId(userId);
        update.setUsername(username);
        update.setUpdateTime(new Date());
        userMapper.updateById(update);
    }

    @Override
    public void updatePassword(Long userId, String oldPassword, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BizException("原密码不正确");
        }
        User update = new User();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(newPassword));
        update.setUpdateTime(new Date());
        userMapper.updateById(update);
    }

    @Override
    public User campusAuthenticate(Long userId, CampusAuthRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }

        String name = request.getName().trim();
        String campusNo = request.getCampusNo().trim();
        String campusType = request.getCampusType();

        // 已认证账号：同一学号/工号幂等放行，其余情况不允许重复修改
        if (Constants.CAMPUS_AUTH_VERIFIED.equals(user.getCampusAuthStatus())) {
            if (campusNo.equals(user.getCampusNo())) {
                return user;
            }
            throw new BizException("已完成校园身份认证，不能重复修改");
        }

        // 与校园人员库匹配：姓名 + 学号/工号 + 身份类型 + 人员有效
        LambdaQueryWrapper<CampusPerson> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CampusPerson::getCampusNo, campusNo)
                .eq(CampusPerson::getName, name)
                .eq(CampusPerson::getCampusType, campusType)
                .eq(CampusPerson::getEnabled, 1);
        CampusPerson person = campusPersonMapper.selectOne(wrapper);
        if (person == null) {
            throw new BizException("校园人员信息不匹配，请核对姓名、编号和身份类型");
        }

        // 一个学号/工号只能绑定一个账号
        Long used = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getCampusNo, campusNo)
                .ne(User::getId, userId));
        if (used != null && used > 0) {
            throw new BizException("该学号/工号已被其他账号认证");
        }

        Date now = new Date();
        int updated = userMapper.bindCampusIdentity(userId, Constants.CAMPUS_AUTH_VERIFIED,
                campusType, campusNo, name, now);
        if (updated != 1) {
            User fresh = userMapper.selectById(userId);
            if (fresh != null && Constants.CAMPUS_AUTH_VERIFIED.equals(fresh.getCampusAuthStatus())) {
                return fresh;
            }
            throw new BizException("校园身份认证失败，请稍后重试");
        }
        return userMapper.selectById(userId);
    }

    @Override
    public void updateStatus(Long id, Integer status, Long operatorId) {
        if (operatorId != null && operatorId.equals(id)) {
            throw new BizException("不能停用自己的账号");
        }
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (status == null || (status != Constants.YES && status != Constants.NO)) {
            throw new BizException("账号状态取值非法");
        }
        User update = new User();
        update.setId(id);
        update.setStatus(status);
        update.setUpdateTime(new Date());
        userMapper.updateById(update);
    }
}
