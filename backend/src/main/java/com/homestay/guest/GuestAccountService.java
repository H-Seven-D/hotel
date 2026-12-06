package com.homestay.guest;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.homestay.booking.entity.Booking;
import com.homestay.booking.mapper.BookingMapper;
import com.homestay.common.BusinessException;
import com.homestay.common.PageResponse;
import com.homestay.customer.entity.Customer;
import com.homestay.customer.mapper.CustomerMapper;
import com.homestay.system.entity.LoginSession;
import com.homestay.system.entity.SysUser;
import com.homestay.system.mapper.LoginSessionMapper;
import com.homestay.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GuestAccountService {

    private final SysUserMapper userMapper;
    private final CustomerMapper customerMapper;
    private final BookingMapper bookingMapper;
    private final LoginSessionMapper loginSessionMapper;
    private final PasswordEncoder passwordEncoder;

    public PageResponse<GuestAccountView> page(long current, long size, String keyword, Integer status) {
        LambdaQueryWrapper<SysUser> query = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getRole, "GUEST")
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(SysUser::getUsername, keyword)
                        .or().like(SysUser::getRealName, keyword)
                        .or().like(SysUser::getPhone, keyword))
                .eq(status != null, SysUser::getStatus, status)
                .orderByDesc(SysUser::getCreatedAt);
        Page<SysUser> page = userMapper.selectPage(Page.of(current, size), query);
        Set<Long> userIds = page.getRecords().stream().map(SysUser::getId).collect(Collectors.toSet());
        Map<Long, Customer> customers = userIds.isEmpty() ? Map.of() :
                customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                                .in(Customer::getUserId, userIds))
                        .stream().collect(Collectors.toMap(Customer::getUserId, Function.identity()));
        List<GuestAccountView> records = page.getRecords().stream().map(user -> {
            Customer customer = customers.get(user.getId());
            long bookingCount = customer == null ? 0 :
                    bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                            .eq(Booking::getCustomerId, customer.getId()));
            return new GuestAccountView(
                    user.getId(), user.getRealName(), user.getPhone(), user.getStatus(),
                    user.getCreatedAt(), customer == null ? null : customer.getId(),
                    customer == null ? null : customer.getEmail(), bookingCount);
        }).toList();
        return new PageResponse<>(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Transactional
    public void updateStatus(Long userId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("账号状态不正确");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"GUEST".equals(user.getRole())) {
            throw new BusinessException("游客账号不存在");
        }
        user.setStatus(status);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        if (status == 0) {
            loginSessionMapper.update(null, new LambdaUpdateWrapper<LoginSession>()
                    .eq(LoginSession::getUserId, userId)
                    .eq(LoginSession::getOnlineStatus, "ONLINE")
                    .set(LoginSession::getOnlineStatus, "OFFLINE")
                    .set(LoginSession::getLogoutTime, LocalDateTime.now()));
        }
    }

    public List<CustomerOption> unboundCustomers() {
        return customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                        .isNull(Customer::getUserId)
                        .orderByDesc(Customer::getCreatedAt))
                .stream()
                .map(customer -> new CustomerOption(
                        customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail()))
                .toList();
    }

    @Transactional
    public void createForCustomer(BindCustomerRequest request) {
        if (!StringUtils.hasText(request.password()) || request.password().length() < 8) {
            throw new BusinessException("初始密码至少需要 8 个字符");
        }
        Customer customer = customerMapper.selectById(request.customerId());
        if (customer == null) {
            throw new BusinessException("客户档案不存在");
        }
        if (customer.getUserId() != null) {
            throw new BusinessException("该客户已经绑定游客账号");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, customer.getPhone())) > 0) {
            throw new BusinessException("该手机号已存在登录账号");
        }

        SysUser user = new SysUser();
        user.setUsername(customer.getPhone());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRealName(customer.getName());
        user.setPhone(customer.getPhone());
        user.setRole("GUEST");
        user.setStatus(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);

        customer.setUserId(user.getId());
        customer.setUpdatedAt(LocalDateTime.now());
        customerMapper.updateById(customer);
    }

    public record CustomerOption(Long id, String name, String phone, String email) {
    }

    public record BindCustomerRequest(
            @jakarta.validation.constraints.NotNull(message = "请选择客户档案") Long customerId,
            @jakarta.validation.constraints.NotBlank(message = "请输入初始密码")
            @jakarta.validation.constraints.Size(min = 8, message = "初始密码至少需要 8 个字符") String password
    ) {
    }

    public record GuestAccountView(
            Long userId, String realName, String phone, Integer status,
            LocalDateTime createdAt, Long customerId, String email, long bookingCount) {
    }
}
