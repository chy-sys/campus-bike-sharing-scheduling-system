package com.campus.bike.system.security;

import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.utils.JwtUtil;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.mapper.UserMapper;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

/**
 * JWT 认证过滤器：解析请求头中的 Bearer Token，校验通过后写入 SecurityContext。
 * 不标注 @Component，由 SecurityConfig 手动创建，避免被 Servlet 容器重复注册。
 * <p>
 * 每次请求均回查数据库用户状态与角色：账号停用、角色变更、注销拉黑后旧 token 立即失效。
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final TokenBlacklist tokenBlacklist;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, UserMapper userMapper, TokenBlacklist tokenBlacklist) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
        this.tokenBlacklist = tokenBlacklist;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(AUTHORIZATION_HEADER);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length());
            if (jwtUtil.validateToken(token)) {
                // 刷新令牌只能用于 /auth/refresh，不能当作访问令牌访问业务接口
                if ("refresh".equals(jwtUtil.getTypeFromToken(token))) {
                    filterChain.doFilter(request, response);
                    return;
                }
                // 注销黑名单：退出登录后的 token 在有效期内也不再认可
                if (tokenBlacklist.contains(jwtUtil.getJtiFromToken(token))) {
                    filterChain.doFilter(request, response);
                    return;
                }

                String phone = jwtUtil.getPhoneFromToken(token);
                Long userId = jwtUtil.getUserIdFromToken(token);
                Integer role = jwtUtil.getRoleFromToken(token);

                // 账号被停用后，即使 token 尚未过期也立即失效；
                // 同时以数据库当前角色为准，管理员修改角色后旧 token 立即按新角色鉴权。
                if (userId != null) {
                    User user = userMapper.selectById(userId);
                    if (user == null || user.getStatus() == null
                            || Integer.valueOf(Constants.NO).equals(user.getStatus())) {
                        filterChain.doFilter(request, response);
                        return;
                    }
                    role = user.getRole() == null ? Constants.ROLE_USER : user.getRole();
                }

                // 按角色授予权限：普通用户 / 运维人员 / 管理员
                String authority;
                if (role != null && role == Constants.ROLE_ADMIN) {
                    authority = "ROLE_ADMIN";
                } else if (role != null && role == Constants.ROLE_STAFF) {
                    authority = "ROLE_STAFF";
                } else {
                    authority = "ROLE_USER";
                }

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                phone, null, Collections.singletonList(new SimpleGrantedAuthority(authority)));
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);

                // 供 Controller / Service 直接取当前登录用户信息
                request.setAttribute(Constants.ATTR_USER_ID, userId);
                request.setAttribute(Constants.ATTR_PHONE, phone);
                request.setAttribute(Constants.ATTR_ROLE, role);
            }
        }
        filterChain.doFilter(request, response);
    }
}
