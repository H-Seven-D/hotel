package com.homestay.booking.controller;

import com.homestay.booking.entity.Booking;
import com.homestay.booking.service.BookingService;
import com.homestay.common.ApiResponse;
import com.homestay.common.PageResponse;
import com.homestay.security.SecurityUtils;
import com.homestay.system.log.AuditAction;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @GetMapping
    public ApiResponse<PageResponse<Booking>> page(
            @RequestParam(value = "current", defaultValue = "1") long current,
            @RequestParam(value = "size", defaultValue = "10") long size,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "propertyId", required = false) Long propertyId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(bookingService.page(
                current, size, keyword, status, propertyId, startDate, endDate));
    }

    @PostMapping
    @AuditAction(module = "预订管理", action = "新增预订")
    public ApiResponse<Booking> create(@Valid @RequestBody BookingService.BookingRequest request) {
        return ApiResponse.success(bookingService.create(request, SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}")
    @AuditAction(module = "预订管理", action = "修改预订")
    public ApiResponse<Booking> update(@PathVariable("id") Long id,
                                       @Valid @RequestBody BookingService.BookingRequest request) {
        return ApiResponse.success(bookingService.update(id, request));
    }

    @PostMapping("/{id}/confirm")
    @AuditAction(module = "预订管理", action = "确认游客预订")
    public ApiResponse<Booking> confirm(@PathVariable("id") Long id) {
        return ApiResponse.success(bookingService.confirm(id, SecurityUtils.currentUser()));
    }
    @PostMapping("/{id}/check-in")
    @AuditAction(module = "入住管理", action = "办理入住")
    public ApiResponse<Booking> checkIn(@PathVariable("id") Long id) {
        return ApiResponse.success(bookingService.checkIn(id));
    }

    @PostMapping("/{id}/check-out")
    @AuditAction(module = "入住管理", action = "办理退房")
    public ApiResponse<Booking> checkOut(@PathVariable("id") Long id) {
        return ApiResponse.success(bookingService.checkOut(id));
    }

    @PostMapping("/{id}/cancel")
    @AuditAction(module = "预订管理", action = "取消预订")
    public ApiResponse<Booking> cancel(@PathVariable("id") Long id) {
        return ApiResponse.success(bookingService.cancel(id));
    }
}

