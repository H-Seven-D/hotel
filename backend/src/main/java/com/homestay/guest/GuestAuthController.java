package com.homestay.guest;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.homestay.common.ApiResponse;
import com.homestay.common.BusinessException;
import com.homestay.customer.entity.Customer;
import com.homestay.customer.mapper.CustomerMapper;
import com.homestay.security.AuthUser;
import com.homestay.security.JwtService;
import com.homestay.security.SecurityUtils;
import com.homestay.system.entity.LoginSession;
import com.homestay.system.entity.SysUser;
import com.homestay.system.mapper.LoginSessionMapper;
import com.homestay.system.mapper.SysUserMapper;
import com.homestay.system.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/guest")
@RequiredArgsConstructor
public class GuestAuthController {

    private final SysUserMapper userMapper;
    private final CustomerMapper customerMapper;
    private final LoginSessionMapper loginSessionMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    @PostMapping("/auth/register")
    @Transactional
    public ApiResponse<Void> register(@Valid @RequestBody RegisterRequest request) {
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.phone())) > 0) {
            throw new BusinessException("该手机号已注册");
        }
        if (customerMapper.selectCount(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getPhone, request.phone())) > 0) {
            throw new BusinessException("该手机号已有客户档案，请联系前台处理");
        }

        SysUser user = new SysUser();
        user.setUsername(request.phone());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRealName(request.name());
        user.setPhone(request.phone());
        user.setRole("GUEST");
        user.setStatus(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);

        Customer customer = new Customer();
        customer.setName(request.name());
        customer.setPhone(request.phone());
        customer.setUserId(user.getId());
        customer.setEmail(request.email());
        customer.setCreatedAt(LocalDateTime.now());
        customer.setUpdatedAt(LocalDateTime.now());
        customerMapper.insert(customer);
        return ApiResponse.success();
    }

    @PostMapping("/auth/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                            HttpServletRequest servletRequest) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.phone())
                .last("LIMIT 1"));
        if (user == null || user.getStatus() == null || user.getStatus() != 1
                || !"GUEST".equals(user.getRole())
                || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BusinessException(401, "手机号或密码不正确，或账号已停用");
        }

        LoginSession session = new LoginSession();
        session.setUserId(user.getId());
        session.setUsername(user.getUsername());
        session.setRealName(user.getRealName());
        session.setRole(user.getRole());
        session.setLoginTime(LocalDateTime.now());
        session.setOnlineStatus("ONLINE");
        session.setIpAddress(clientIp(servletRequest));
        session.setUserAgent(servletRequest.getHeader("User-Agent"));
        loginSessionMapper.insert(session);

        AuthUser authUser = new AuthUser(
                user.getId(), user.getUsername(), user.getRealName(), user.getRole(), session.getId());
        auditService.record(authUser, "游客认证", "游客登录",
                servletRequest.getMethod(), servletRequest.getRequestURI(),
                session.getIpAddress(), "SUCCESS");
        return ApiResponse.success(new LoginResponse(jwtService.generateToken(authUser), authUser));
    }

    @GetMapping("/profile")
    public ApiResponse<ProfileResponse> profile() {
        AuthUser user = SecurityUtils.currentUser();
        Customer customer = requireCustomer(user.id());
        return ApiResponse.success(new ProfileResponse(
                customer.getName(), customer.getPhone(), customer.getEmail(), customer.getRemark()));
    }

    @PutMapping("/profile")
    public ApiResponse<ProfileResponse> updateProfile(@Valid @RequestBody ProfileRequest request) {
        AuthUser user = SecurityUtils.currentUser();
        Customer customer = requireCustomer(user.id());
        customer.setName(request.name());
        customer.setEmail(request.email());
        customer.setRemark(request.remark());
        customer.setUpdatedAt(LocalDateTime.now());
        customerMapper.updateById(customer);
        SysUser sysUser = userMapper.selectById(user.id());
        if (sysUser != null) {
            sysUser.setRealName(request.name());
            sysUser.setUpdatedAt(LocalDateTime.now());
            userMapper.updateById(sysUser);
        }
        return ApiResponse.success(new ProfileResponse(
                customer.getName(), customer.getPhone(), customer.getEmail(), customer.getRemark()));
    }

    private Customer requireCustomer(Long userId) {
        Customer customer = customerMapper.selectOne(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getUserId, userId)
                .last("LIMIT 1"));
        if (customer == null) {
            throw new BusinessException("游客客户档案不存在");
        }
        return customer;
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public record RegisterRequest(
            @NotBlank(message = "请输入姓名") String name,
            @NotBlank(message = "请输入手机号")
            @Pattern(regexp = "^1\\d{10}$", message = "请输入正确的 11 位手机号") String phone,
            @NotBlank(message = "请输入密码")
            @Size(min = 8, message = "密码至少需要 8 个字符") String password,
            @Email(message = "邮箱格式不正确") String email
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "请输入手机号") String phone,
            @NotBlank(message = "请输入密码") String password
    ) {
    }

    public record ProfileRequest(
            @NotBlank(message = "请输入姓名") String name,
            @Email(message = "邮箱格式不正确") String email,
            String remark
    ) {
    }

    public record ProfileResponse(String name, String phone, String email, String remark) {
    }

    public record LoginResponse(String token, AuthUser user) {
    }
}
