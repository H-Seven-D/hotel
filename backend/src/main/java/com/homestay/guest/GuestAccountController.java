package com.homestay.guest;

import com.homestay.common.ApiResponse;
import com.homestay.common.PageResponse;
import com.homestay.system.log.AuditAction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/guests")
@RequiredArgsConstructor
public class GuestAccountController {

    private final GuestAccountService guestAccountService;

    @GetMapping
    public ApiResponse<PageResponse<GuestAccountService.GuestAccountView>> page(
            @RequestParam(value = "current", defaultValue = "1") long current,
            @RequestParam(value = "size", defaultValue = "10") long size,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) Integer status) {
        return ApiResponse.success(guestAccountService.page(current, size, keyword, status));
    }

    @GetMapping("/unbound-customers")
    public ApiResponse<List<GuestAccountService.CustomerOption>> unboundCustomers() {
        return ApiResponse.success(guestAccountService.unboundCustomers());
    }

    @PostMapping("/bind")
    @AuditAction(module = "游客账号", action = "为已有客户开通游客账号")
    public ApiResponse<Void> bindCustomer(
            @Valid @RequestBody GuestAccountService.BindCustomerRequest request) {
        guestAccountService.createForCustomer(request);
        return ApiResponse.success();
    }

    @PutMapping("/{userId}/status")
    @AuditAction(module = "游客账号", action = "调整游客账号状态")
    public ApiResponse<Void> updateStatus(@PathVariable("userId") Long userId,
                                          @Valid @RequestBody StatusRequest request) {
        guestAccountService.updateStatus(userId, request.status());
        return ApiResponse.success();
    }

    public record StatusRequest(
            @NotNull(message = "请选择账号状态") Integer status
    ) {
    }
}
