package com.homestay.guest;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.homestay.booking.entity.Booking;
import com.homestay.booking.mapper.BookingMapper;
import com.homestay.common.BusinessException;
import com.homestay.property.entity.Property;
import com.homestay.property.entity.Room;
import com.homestay.property.entity.RoomType;
import com.homestay.property.mapper.PropertyMapper;
import com.homestay.property.mapper.RoomMapper;
import com.homestay.property.mapper.RoomTypeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PublicPortalService {

    private static final Set<String> ACTIVE_BOOKING_STATUSES =
            Set.of("PENDING", "CONFIRMED", "CHECKED_IN");

    private final PropertyMapper propertyMapper;
    private final RoomTypeMapper roomTypeMapper;
    private final RoomMapper roomMapper;
    private final BookingMapper bookingMapper;

    public List<PropertySummary> properties() {
        List<Property> properties = propertyMapper.selectList(new LambdaQueryWrapper<Property>()
                .eq(Property::getStatus, "ACTIVE")
                .orderByAsc(Property::getId));
        return properties.stream().map(this::toSummary).toList();
    }

    public PropertyDetail detail(Long propertyId) {
        Property property = propertyMapper.selectById(propertyId);
        if (property == null || !"ACTIVE".equals(property.getStatus())) {
            throw new BusinessException("门店不存在或暂停营业");
        }
        List<RoomType> roomTypes = roomTypeMapper.selectList(new LambdaQueryWrapper<RoomType>()
                .eq(RoomType::getPropertyId, propertyId)
                .eq(RoomType::getStatus, "ACTIVE")
                .orderByAsc(RoomType::getBasePrice));
        BigDecimal minPrice = roomTypes.stream()
                .map(RoomType::getBasePrice)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        return new PropertyDetail(property, roomTypes, minPrice);
    }

    public List<AvailableRoom> availableRooms(Long propertyId, LocalDate checkInDate,
                                               LocalDate checkOutDate, Integer guestCount) {
        if (checkInDate == null || checkOutDate == null || !checkOutDate.isAfter(checkInDate)) {
            throw new BusinessException("退房日期必须晚于入住日期");
        }
        if (checkInDate.isBefore(LocalDate.now())) {
            throw new BusinessException("入住日期不能早于今天");
        }
        if (guestCount == null || guestCount < 1 || guestCount > 20) {
            throw new BusinessException("请输入正确的入住人数");
        }
        Property property = propertyMapper.selectById(propertyId);
        if (property == null || !"ACTIVE".equals(property.getStatus())) {
            throw new BusinessException("门店不存在或暂停营业");
        }
        List<RoomType> roomTypes = roomTypeMapper.selectList(new LambdaQueryWrapper<RoomType>()
                .eq(RoomType::getPropertyId, propertyId)
                .eq(RoomType::getStatus, "ACTIVE"));
        Map<Long, RoomType> typeMap = roomTypes.stream()
                .filter(type -> type.getCapacity() >= guestCount)
                .collect(Collectors.toMap(RoomType::getId, Function.identity()));
        if (typeMap.isEmpty()) {
            return List.of();
        }
        List<Room> rooms = roomMapper.selectList(new LambdaQueryWrapper<Room>()
                .eq(Room::getPropertyId, propertyId)
                .in(Room::getRoomTypeId, typeMap.keySet())
                .ne(Room::getStatus, "MAINTENANCE"));
        if (rooms.isEmpty()) {
            return List.of();
        }
        Set<Long> occupiedRoomIds = bookingMapper.selectList(new LambdaQueryWrapper<Booking>()
                        .in(Booking::getRoomId, rooms.stream().map(Room::getId).toList())
                        .in(Booking::getStatus, ACTIVE_BOOKING_STATUSES)
                        .lt(Booking::getCheckInDate, checkOutDate)
                        .gt(Booking::getCheckOutDate, checkInDate))
                .stream()
                .map(Booking::getRoomId)
                .collect(Collectors.toSet());
        long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        return rooms.stream()
                .filter(room -> !occupiedRoomIds.contains(room.getId()))
                .map(room -> {
                    RoomType type = typeMap.get(room.getRoomTypeId());
                    BigDecimal total = type.getBasePrice()
                            .multiply(BigDecimal.valueOf(nights))
                            .setScale(2, RoundingMode.HALF_UP);
                    return new AvailableRoom(
                            room.getId(), room.getRoomNo(), type.getId(), type.getName(),
                            propertyId, property.getName(), type.getCapacity(),
                            type.getBasePrice(), total, type.getDescription());
                })
                .sorted(Comparator.comparing(AvailableRoom::basePrice))
                .toList();
    }

    private PropertySummary toSummary(Property property) {
        List<RoomType> types = roomTypeMapper.selectList(new LambdaQueryWrapper<RoomType>()
                .eq(RoomType::getPropertyId, property.getId())
                .eq(RoomType::getStatus, "ACTIVE"));
        BigDecimal minPrice = types.stream().map(RoomType::getBasePrice)
                .min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        long roomCount = roomMapper.selectCount(new LambdaQueryWrapper<Room>()
                .eq(Room::getPropertyId, property.getId())
                .ne(Room::getStatus, "MAINTENANCE"));
        return new PropertySummary(
                property.getId(), property.getName(), property.getType(), property.getAddress(),
                property.getPhone(), property.getDescription(), minPrice, roomCount, types.size());
    }

    public record PropertySummary(
            Long id, String name, String type, String address, String phone,
            String description, BigDecimal minPrice, long roomCount, int roomTypeCount) {
    }

    public record PropertyDetail(Property property, List<RoomType> roomTypes, BigDecimal minPrice) {
    }

    public record AvailableRoom(
            Long roomId, String roomNo, Long roomTypeId, String roomTypeName,
            Long propertyId, String propertyName, Integer capacity, BigDecimal basePrice,
            BigDecimal totalAmount, String description) {
    }
}
