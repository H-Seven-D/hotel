package com.homestay.guest;

import com.homestay.booking.entity.Booking;
import com.homestay.booking.service.GuestBookingService;
import com.homestay.common.ApiResponse;
import com.homestay.common.PageResponse;
import com.homestay.security.SecurityUtils;
import com.homestay.system.log.AuditAction;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/guest/bookings")
@RequiredArgsConstructor
public class GuestBookingController {

    private final GuestBookingService guestBookingService;

    @GetMapping
    public ApiResponse<PageResponse<Booking>> page(
            @RequestParam(value = "current", defaultValue = "1") long current,
            @RequestParam(value = "size", defaultValue = "10") long size,
            @RequestParam(value = "status", required = false) String status) {
        return ApiResponse.success(guestBookingService.page(
                SecurityUtils.currentUser(), current, size, status));
    }

    @PostMapping
    @AuditAction(module = "游客预订", action = "提交游客预订")
    public ApiResponse<Booking> create(
            @Valid @RequestBody GuestBookingService.GuestBookingRequest request) {
        return ApiResponse.success(guestBookingService.create(
                request, SecurityUtils.currentUser()));
    }

    @PostMapping("/{id}/cancel")
    @AuditAction(module = "游客预订", action = "取消游客预订")
    public ApiResponse<Booking> cancel(@PathVariable("id") Long id) {
        return ApiResponse.success(guestBookingService.cancel(
                id, SecurityUtils.currentUser()));
    }
}
