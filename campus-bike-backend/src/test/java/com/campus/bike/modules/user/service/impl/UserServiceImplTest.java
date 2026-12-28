package com.campus.bike.modules.user.service.impl;

import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.common.utils.JwtUtil;
import com.campus.bike.modules.user.dto.CampusAuthRequest;
import com.campus.bike.modules.user.entity.CampusPerson;
import com.campus.bike.modules.user.entity.User;
import com.campus.bike.modules.user.mapper.CampusPersonMapper;
import com.campus.bike.modules.user.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 校园身份认证规则测试：只验证匹配、防重复与占用，不依赖数据库。
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @InjectMocks
    private UserServiceImpl service;

    @Mock
    private UserMapper userMapper;
    @Mock
    private CampusPersonMapper campusPersonMapper;
    @Mock
    private JwtUtil jwtUtil;
    @Mock
    private PasswordEncoder passwordEncoder;

    private CampusAuthRequest request() {
        CampusAuthRequest request = new CampusAuthRequest();
        request.setName("演示学生一");
        request.setCampusNo("202309512120");
        request.setCampusType(Constants.CAMPUS_TYPE_STUDENT);
        return request;
    }

    private User unverifiedUser() {
        User user = new User();
        user.setId(100L);
        user.setStatus(Constants.YES);
        user.setCampusAuthStatus(Constants.CAMPUS_AUTH_UNVERIFIED);
        return user;
    }

    @Test
    void campusAuthenticateMatchingPersonSucceeds() {
        CampusPerson person = new CampusPerson();
        person.setName("演示学生一");
        person.setCampusNo("202309512120");
        person.setCampusType(Constants.CAMPUS_TYPE_STUDENT);
        person.setEnabled(1);

        when(userMapper.selectById(100L)).thenReturn(unverifiedUser());
        when(campusPersonMapper.selectOne(any())).thenReturn(person);
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.bindCampusIdentity(anyLong(), anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(1);
        when(userMapper.selectById(100L)).thenReturn(unverifiedUser());

        User result = service.campusAuthenticate(100L, request());

        verify(userMapper).bindCampusIdentity(anyLong(), anyString(), anyString(), anyString(), anyString(), any());
        assertThat(result).isNotNull();
    }

    @Test
    void campusAuthenticateMismatchIsRejected() {
        when(userMapper.selectById(100L)).thenReturn(unverifiedUser());
        when(campusPersonMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> service.campusAuthenticate(100L, request()))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不匹配");

        verify(userMapper, never()).bindCampusIdentity(anyLong(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void campusAuthenticateDuplicateCampusNoIsRejected() {
        CampusPerson person = new CampusPerson();
        person.setName("演示学生一");
        person.setCampusNo("202309512120");
        person.setCampusType(Constants.CAMPUS_TYPE_STUDENT);
        person.setEnabled(1);

        when(userMapper.selectById(100L)).thenReturn(unverifiedUser());
        when(campusPersonMapper.selectOne(any())).thenReturn(person);
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.campusAuthenticate(100L, request()))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已被其他账号");

        verify(userMapper, never()).bindCampusIdentity(anyLong(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void campusAuthenticateVerifiedUserSameNoIsIdempotent() {
        User user = unverifiedUser();
        user.setCampusAuthStatus(Constants.CAMPUS_AUTH_VERIFIED);
        user.setCampusNo("202309512120");
        when(userMapper.selectById(100L)).thenReturn(user);

        User result = service.campusAuthenticate(100L, request());

        assertThat(result).isSameAs(user);
        verify(userMapper, never()).bindCampusIdentity(anyLong(), anyString(), anyString(), anyString(), anyString(), any());
    }
}
