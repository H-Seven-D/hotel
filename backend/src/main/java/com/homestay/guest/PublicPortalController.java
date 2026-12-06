package com.homestay.guest;

import com.homestay.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicPortalController {

    private final PublicPortalService publicPortalService;

    @GetMapping("/properties")
    public ApiResponse<List<PublicPortalService.PropertySummary>> properties() {
        return ApiResponse.success(publicPortalService.properties());
    }

    @GetMapping("/properties/{id}")
    public ApiResponse<PublicPortalService.PropertyDetail> detail(@PathVariable("id") Long id) {
        return ApiResponse.success(publicPortalService.detail(id));
    }

    @GetMapping("/availability")
    public ApiResponse<List<PublicPortalService.AvailableRoom>> availability(
            @RequestParam("propertyId") Long propertyId,
            @RequestParam("checkInDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkInDate,
            @RequestParam("checkOutDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOutDate,
            @RequestParam(value = "guestCount", defaultValue = "1") Integer guestCount) {
        return ApiResponse.success(publicPortalService.availableRooms(
                propertyId, checkInDate, checkOutDate, guestCount));
    }
}
