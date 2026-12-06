package com.homestay.system.service;

import com.homestay.common.BusinessException;
import com.homestay.schedule.mapper.EmployeeScheduleMapper;
import com.homestay.security.AuthUser;
import com.homestay.system.entity.SysUser;
import com.homestay.system.mapper.LoginSessionMapper;
import com.homestay.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private EmployeeScheduleMapper scheduleMapper;
    @Mock
    private LoginSessionMapper loginSessionMapper;
    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;
    private final AuthUser operator = new AuthUser(1L, "admin", "管理员", "ADMIN", 1L);

    @BeforeEach
    void setUp() {
        userService = new UserService(userMapper, scheduleMapper, loginSessionMapper, passwordEncoder);
    }

    @Test
    void staffUpdateShouldRejectGuestAccount() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "GUEST"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> userService.update(9L, updateRequest("EMPLOYEE", 1), operator));

        assertTrue(exception.getMessage().contains("游客账号"));
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void staffPasswordResetShouldRejectGuestAccount() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "GUEST"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> userService.resetPassword(9L, "NewPass@123"));

        assertTrue(exception.getMessage().contains("游客账号"));
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void staffDeleteShouldRejectGuestAccount() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "GUEST"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> userService.delete(9L, operator));

        assertTrue(exception.getMessage().contains("游客账号"));
        verify(userMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void staffUpdateShouldRejectInvalidStatus() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "EMPLOYEE"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> userService.update(2L, updateRequest("EMPLOYEE", 2), operator));

        assertTrue(exception.getMessage().contains("状态"));
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    private SysUser user(Long id, String role) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setRole(role);
        user.setStatus(1);
        return user;
    }

    private UserService.UpdateUserRequest updateRequest(String role, Integer status) {
        return new UserService.UpdateUserRequest("测试员工", "13800000000", role, status);
    }
}
