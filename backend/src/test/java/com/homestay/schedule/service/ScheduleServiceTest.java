package com.homestay.schedule.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.homestay.common.BusinessException;
import com.homestay.property.entity.Property;
import com.homestay.property.mapper.PropertyMapper;
import com.homestay.schedule.mapper.EmployeeScheduleMapper;
import com.homestay.system.entity.SysUser;
import com.homestay.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock
    private EmployeeScheduleMapper scheduleMapper;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private PropertyMapper propertyMapper;

    private ScheduleService scheduleService;

    @BeforeEach
    void setUp() {
        scheduleService = new ScheduleService(scheduleMapper, userMapper, propertyMapper);
    }

    @Test
    void employeeOptionsShouldOnlyQueryInternalStaff() {
        SysUser admin = user(1L, "ADMIN");
        SysUser employee = user(2L, "EMPLOYEE");
        when(userMapper.selectList(any())).thenReturn(List.of(admin, employee));

        List<ScheduleService.EmployeeOption> options = scheduleService.employeeOptions();

        assertEquals(2, options.size());
        ArgumentCaptor<QueryWrapper<SysUser>> captor =
                ArgumentCaptor.forClass(QueryWrapper.class);
        verify(userMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("role IN"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("ADMIN"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("EMPLOYEE"));
    }

    @Test
    void guestAccountShouldNotBeAcceptedForSchedule() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "GUEST"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> scheduleService.create(request(9L)));

        assertTrue(exception.getMessage().contains("不是内部员工"));
    }

    @Test
    void internalEmployeeShouldBeAcceptedForSchedule() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "EMPLOYEE"));
        Property property = new Property();
        property.setId(1L);
        when(propertyMapper.selectById(1L)).thenReturn(property);
        when(scheduleMapper.selectCount(any())).thenReturn(0L);

        var schedule = scheduleService.create(request(2L));

        assertEquals(2L, schedule.getUserId());
        assertEquals("MORNING", schedule.getShift());
    }

    private SysUser user(Long id, String role) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setRole(role);
        user.setStatus(1);
        user.setRealName(role);
        return user;
    }

    private ScheduleService.ScheduleRequest request(Long userId) {
        return new ScheduleService.ScheduleRequest(
                userId, 1L, LocalDate.now().plusDays(5), "MORNING", "SCHEDULED", "测试排班");
    }
}


