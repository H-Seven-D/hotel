package com.homestay.guest;

import com.homestay.common.ApiResponse;
import com.homestay.common.PageResponse;
import com.homestay.system.log.AuditAction;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/guests")
@RequiredArgsConstructor
public class GuestAccountController {

    private final GuestAccountService guestAccountService;

    @GetMapping
    public ApiResponse<PageResponse<GuestAccountService.GuestAccountView>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return ApiResponse.success(guestAccountService.page(current, size, keyword, status));
    }

    @PutMapping("/{userId}/status")
    @AuditAction(module = "游客账号", action = "调整游客账号状态")
    public ApiResponse<Void> updateStatus(@PathVariable Long userId,
                                          @RequestBody StatusRequest request) {
        guestAccountService.updateStatus(userId, request.status());
        return ApiResponse.success();
    }

    public record StatusRequest(
            @NotNull(message = "请选择账号状态") Integer status
    ) {
    }
}
