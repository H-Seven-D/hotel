package com.homestay.booking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.homestay.booking.entity.Booking;
import com.homestay.booking.mapper.BookingMapper;
import com.homestay.common.BusinessException;
import com.homestay.common.PageResponse;
import com.homestay.customer.entity.Customer;
import com.homestay.customer.mapper.CustomerMapper;
import com.homestay.property.entity.Property;
import com.homestay.property.entity.Room;
import com.homestay.property.entity.RoomType;
import com.homestay.property.mapper.PropertyMapper;
import com.homestay.property.mapper.RoomMapper;
import com.homestay.property.mapper.RoomTypeMapper;
import com.homestay.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GuestBookingService {

    private static final Set<String> ACTIVE_STATUSES =
            Set.of("PENDING", "CONFIRMED", "CHECKED_IN");

    private final BookingMapper bookingMapper;
    private final CustomerMapper customerMapper;
    private final PropertyMapper propertyMapper;
    private final RoomMapper roomMapper;
    private final RoomTypeMapper roomTypeMapper;

    public PageResponse<Booking> page(AuthUser guest, long current, long size, String status) {
        Customer customer = requireCustomer(guest);
        LambdaQueryWrapper<Booking> query = new LambdaQueryWrapper<Booking>()
                .eq(Booking::getCustomerId, customer.getId())
                .eq(StringUtils.hasText(status), Booking::getStatus, status)
                .orderByDesc(Booking::getCreatedAt);
        Page<Booking> page = bookingMapper.selectPage(Page.of(current, size), query);
        enrich(page.getRecords());
        return new PageResponse<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Transactional
    public Booking create(GuestBookingRequest request, AuthUser guest) {
        Customer customer = requireCustomer(guest);
        if (request.checkInDate() == null || request.checkOutDate() == null
                || !request.checkOutDate().isAfter(request.checkInDate())) {
            throw new BusinessException("退房日期必须晚于入住日期");
        }
        if (request.checkInDate().isBefore(LocalDate.now())) {
            throw new BusinessException("入住日期不能早于今天");
        }
        Property property = propertyMapper.selectById(request.propertyId());
        if (property == null || !"ACTIVE".equals(property.getStatus())) {
            throw new BusinessException("所选门店不可预订");
        }
        Room room = roomMapper.selectByIdForUpdate(request.roomId());
        if (room == null || !request.propertyId().equals(room.getPropertyId())) {
            throw new BusinessException("所选房间不属于该门店");
        }
        if ("MAINTENANCE".equals(room.getStatus())) {
            throw new BusinessException("该房间正在维护，不能预订");
        }
        RoomType roomType = roomTypeMapper.selectById(room.getRoomTypeId());
        if (roomType == null || !"ACTIVE".equals(roomType.getStatus())) {
            throw new BusinessException("房型当前不可预订");
        }
        if (request.guestCount() == null || request.guestCount() < 1
                || request.guestCount() > roomType.getCapacity()) {
            throw new BusinessException("入住人数超过房型可容纳人数");
        }
        long overlap = bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getRoomId, request.roomId())
                .in(Booking::getStatus, ACTIVE_STATUSES)
                .lt(Booking::getCheckInDate, request.checkOutDate())
                .gt(Booking::getCheckOutDate, request.checkInDate()));
        if (overlap > 0) {
            throw new BusinessException("该房间在所选日期内已被预订");
        }

        long nights = ChronoUnit.DAYS.between(request.checkInDate(), request.checkOutDate());
        Booking booking = new Booking();
        booking.setBookingNo("GY" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + ThreadLocalRandom.current().nextInt(1000, 10000));
        booking.setPropertyId(request.propertyId());
        booking.setRoomId(request.roomId());
        booking.setCustomerId(customer.getId());
        booking.setCheckInDate(request.checkInDate());
        booking.setCheckOutDate(request.checkOutDate());
        booking.setGuestCount(request.guestCount());
        booking.setTotalAmount(roomType.getBasePrice()
                .multiply(BigDecimal.valueOf(nights))
                .setScale(2, RoundingMode.HALF_UP));
        booking.setStatus("PENDING");
        booking.setSource("GUEST");
        booking.setRemark(request.remark());
        booking.setCreatedBy(guest.id());
        booking.setCreatedAt(LocalDateTime.now());
        booking.setUpdatedAt(LocalDateTime.now());
        bookingMapper.insert(booking);

        if ("AVAILABLE".equals(room.getStatus())) {
            room.setStatus("RESERVED");
            room.setUpdatedAt(LocalDateTime.now());
            roomMapper.updateById(room);
        }
        return booking;
    }

    @Transactional
    public Booking cancel(Long id, AuthUser guest) {
        Customer customer = requireCustomer(guest);
        Booking booking = bookingMapper.selectById(id);
        if (booking == null) {
            throw new BusinessException("预订记录不存在");
        }
        if (!customer.getId().equals(booking.getCustomerId())) {
            throw new BusinessException(403, "不能操作其他游客的预订");
        }
        if (booking.getCheckInDate().isBefore(LocalDate.now())) {
            throw new BusinessException("入住日期已过，不能由游客取消");
        }
        if (!"PENDING".equals(booking.getStatus()) && !"CONFIRMED".equals(booking.getStatus())) {
            throw new BusinessException("当前预订状态不允许取消");
        }
        booking.setStatus("CANCELLED");
        booking.setUpdatedAt(LocalDateTime.now());
        bookingMapper.updateById(booking);
        Room room = roomMapper.selectByIdForUpdate(booking.getRoomId());
        if (room != null && "RESERVED".equals(room.getStatus())
                && !hasOtherActiveBookings(room.getId(), booking.getId())) {
            room.setStatus("AVAILABLE");
            room.setUpdatedAt(LocalDateTime.now());
            roomMapper.updateById(room);
        }
        return booking;
    }

    private boolean hasOtherActiveBookings(Long roomId, Long excludeBookingId) {
        return bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getRoomId, roomId)
                .in(Booking::getStatus, ACTIVE_STATUSES)
                .ne(Booking::getId, excludeBookingId)
                .ge(Booking::getCheckOutDate, LocalDate.now())) > 0;
    }
    private Customer requireCustomer(AuthUser guest) {
        Customer customer = customerMapper.selectOne(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getUserId, guest.id())
                .last("LIMIT 1"));
        if (customer == null) {
            throw new BusinessException("游客客户档案不存在，请重新登录后再试");
        }
        return customer;
    }

    private void enrich(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return;
        }
        Set<Long> propertyIds = bookings.stream().map(Booking::getPropertyId).collect(Collectors.toSet());
        Set<Long> roomIds = bookings.stream().map(Booking::getRoomId).collect(Collectors.toSet());
        Set<Long> customerIds = bookings.stream().map(Booking::getCustomerId).collect(Collectors.toSet());
        Map<Long, Property> properties = propertyMapper.selectBatchIds(propertyIds).stream()
                .collect(Collectors.toMap(Property::getId, Function.identity()));
        Map<Long, Room> rooms = roomMapper.selectBatchIds(roomIds).stream()
                .collect(Collectors.toMap(Room::getId, Function.identity()));
        Map<Long, Customer> customers = customerMapper.selectBatchIds(customerIds).stream()
                .collect(Collectors.toMap(Customer::getId, Function.identity()));
        bookings.forEach(booking -> {
            Property property = properties.get(booking.getPropertyId());
            Room room = rooms.get(booking.getRoomId());
            Customer customer = customers.get(booking.getCustomerId());
            booking.setPropertyName(property == null ? "" : property.getName());
            booking.setRoomNo(room == null ? "" : room.getRoomNo());
            booking.setCustomerName(customer == null ? "" : customer.getName());
            booking.setCustomerPhone(customer == null ? "" : customer.getPhone());
        });
    }

    public record GuestBookingRequest(
            @jakarta.validation.constraints.NotNull(message = "请选择门店") Long propertyId,
            @jakarta.validation.constraints.NotNull(message = "请选择房间") Long roomId,
            @jakarta.validation.constraints.NotNull(message = "请选择入住日期") LocalDate checkInDate,
            @jakarta.validation.constraints.NotNull(message = "请选择退房日期") LocalDate checkOutDate,
            @jakarta.validation.constraints.NotNull(message = "请输入入住人数") Integer guestCount,
            String remark
    ) {
    }
}


