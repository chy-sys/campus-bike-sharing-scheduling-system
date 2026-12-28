package com.campus.bike.modules.user.controller;

import com.campus.bike.common.R;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.utils.JwtUtil;
import com.campus.bike.modules.user.dto.CodeLoginRequest;
import com.campus.bike.modules.user.dto.LoginRequest;
import com.campus.bike.modules.user.dto.LoginResponse;
import com.campus.bike.modules.user.dto.RefreshRequest;
import com.campus.bike.modules.user.dto.RegisterRequest;
import com.campus.bike.modules.user.dto.WeChatBindRequest;
import com.campus.bike.modules.user.dto.WeChatLoginRequest;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.service.UserService;
import com.campus.bike.system.security.TokenBlacklist;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private TokenBlacklist tokenBlacklist;

    /** 微信小程序凭证，未配置时微信登录不可用 */
    @Value("${wx.appid:}")
    private String wxAppid;

    @Value("${wx.secret:}")
    private String wxSecret;

    @PostMapping("/register")
    public R<Void> register(@Valid @RequestBody RegisterRequest request) {
        // 开发阶段：验证码固定为 "123456"
        if (!"123456".equals(request.getVerifyCode())) {
            return R.fail("验证码错误");
        }
        boolean success = userService.register(request.getPhone(), request.getPassword(), request.getUsername());
        return success ? R.ok("注册成功", null) : R.fail("手机号已存在");
    }

    @PostMapping("/login")
    public R<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        String token = userService.login(request.getPhone(), request.getPassword());
        if (token == null) {
            return R.fail(401, "手机号或密码错误");
        }
        User user = userService.getUserByPhone(request.getPhone());
        return R.ok("登录成功", buildLoginResponse(token, user));
    }

    /**
     * 验证码登录：Android 学生端使用，开发环境验证码固定 123456
     */
    @PostMapping("/login/code")
    public R<LoginResponse> loginByCode(@Valid @RequestBody CodeLoginRequest request) {
        String token = userService.loginByCode(request.getPhone(), request.getVerifyCode());
        if (token == null) {
            return R.fail(401, "手机号未注册或验证码错误");
        }
        User user = userService.getUserByPhone(request.getPhone());
        return R.ok("登录成功", buildLoginResponse(token, user));
    }

    /**
     * 注销登录：将当前请求携带的 token 拉入黑名单，使其立即失效
     */
    @PostMapping("/logout")
    public R<Void> logout(HttpServletRequest request) {
        String header = request.getHeader(Constants.AUTHORIZATION_HEADER);
        if (header != null && header.startsWith(Constants.BEARER_PREFIX)) {
            String token = header.substring(Constants.BEARER_PREFIX.length());
            try {
                if (jwtUtil.validateToken(token)) {
                    tokenBlacklist.add(jwtUtil.getJtiFromToken(token), jwtUtil.getExpirationFromToken(token));
                }
            } catch (Exception ignored) {
                // token 非法或已过期，无需拉黑
            }
        }
        return R.ok("已退出登录", null);
    }

    /**
     * 微信小程序登录：用 wx.login 的 code 换取 openid
     * 已绑定账号直接返回 token；未绑定返回 openid，前端引导绑定手机号
     */
    @PostMapping("/wechat/login")
    public R<Object> wechatLogin(@Valid @RequestBody WeChatLoginRequest request) {
        if (!StringUtils.hasText(wxAppid) || !StringUtils.hasText(wxSecret)) {
            return R.fail("未配置微信凭证，请在 application.yml 中配置 wx.appid 与 wx.secret");
        }

        String url = "https://api.weixin.qq.com/sns/jscode2session?appid=" + wxAppid
                + "&secret=" + wxSecret + "&js_code=" + request.getCode()
                + "&grant_type=authorization_code";

        JSONObject result;
        try {
            result = JSONUtil.parseObj(HttpUtil.get(url, 5000));
        } catch (Exception e) {
            return R.fail("微信接口调用失败：" + e.getMessage());
        }

        String openid = result.getStr("openid");
        if (!StringUtils.hasText(openid)) {
            return R.fail("微信登录失败：" + result.getStr("errmsg", "code 无效或已过期"));
        }

        User user = userService.getUserByOpenid(openid);
        if (user == null) {
            Map<String, Object> data = new HashMap<>();
            data.put("needBind", true);
            data.put("openid", openid);
            return R.ok("该微信未绑定账号，请先绑定手机号", data);
        }

        String token = userService.loginByOpenid(openid);
        return R.ok("登录成功", buildLoginResponse(token, user));
    }

    /**
     * 绑定微信：校验手机号密码后关联 openid，之后可免密登录
     */
    @PostMapping("/wechat/bind")
    public R<LoginResponse> wechatBind(@Valid @RequestBody WeChatBindRequest request) {
        String token = userService.login(request.getPhone(), request.getPassword());
        if (token == null) {
            return R.fail(401, "手机号或密码错误");
        }
        userService.bindOpenid(request.getOpenid(), request.getPhone());

        User user = userService.getUserByPhone(request.getPhone());
        return R.ok("绑定成功", buildLoginResponse(token, user));
    }

    /**
     * 刷新令牌：用登录时下发的 refresh token 换取新的访问令牌（滚动刷新，旧 refresh token 立即作废）
     */
    @PostMapping("/refresh")
    public R<LoginResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        String refreshToken = request.getRefreshToken();
        if (!StringUtils.hasText(refreshToken) || !jwtUtil.validateToken(refreshToken)) {
            return R.fail(401, "刷新令牌无效或已过期");
        }
        if (!"refresh".equals(jwtUtil.getTypeFromToken(refreshToken))) {
            return R.fail(401, "非法的刷新令牌");
        }
        if (tokenBlacklist.contains(jwtUtil.getJtiFromToken(refreshToken))) {
            return R.fail(401, "刷新令牌已失效，请重新登录");
        }
        Long userId = jwtUtil.getUserIdFromToken(refreshToken);
        User user = userService.getUserById(userId);
        if (user == null || user.getStatus() == null || Integer.valueOf(Constants.NO).equals(user.getStatus())) {
            return R.fail(401, "账号已停用，请重新登录");
        }

        // 滚动刷新：旧 refresh token 拉黑，避免重放；同时按数据库当前角色签发，角色变更即时生效
        tokenBlacklist.add(jwtUtil.getJtiFromToken(refreshToken), jwtUtil.getExpirationFromToken(refreshToken));
        Integer role = user.getRole() == null ? Constants.ROLE_USER : user.getRole();
        String accessToken = jwtUtil.generateToken(user.getId(), user.getPhone(), role);
        return R.ok("刷新成功", buildLoginResponse(accessToken, user));
    }

    private LoginResponse buildLoginResponse(String token, User user) {
        Integer role = user.getRole() == null ? Constants.ROLE_USER : user.getRole();
        LoginResponse data = new LoginResponse(token, user.getId(), user.getUsername(), user.getPhone(), role);
        data.setRefreshToken(jwtUtil.generateRefreshToken(user.getId(), user.getPhone(), role));
        data.setCampusAuthStatus(user.getCampusAuthStatus());
        data.setCampusType(user.getCampusType());
        data.setCampusNoMasked(user.getCampusNoMasked());
        data.setCampusName(user.getCampusName());
        data.setCampusVerifiedAt(user.getCampusVerifiedAt());
        return data;
    }
}
