package com.homestay.property.service;

import com.homestay.booking.mapper.BookingMapper;
import com.homestay.common.BusinessException;
import com.homestay.property.entity.Property;
import com.homestay.property.entity.Room;
import com.homestay.property.entity.RoomType;
import com.homestay.property.mapper.PropertyMapper;
import com.homestay.property.mapper.RoomMapper;
import com.homestay.property.mapper.RoomStatusLogMapper;
import com.homestay.property.mapper.RoomTypeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    @Mock
    private RoomMapper roomMapper;
    @Mock
    private RoomTypeMapper roomTypeMapper;
    @Mock
    private PropertyMapper propertyMapper;
    @Mock
    private RoomStatusLogMapper statusLogMapper;
    @Mock
    private BookingMapper bookingMapper;

    private RoomService roomService;

    @BeforeEach
    void setUp() {
        roomService = new RoomService(
                roomMapper, roomTypeMapper, propertyMapper, statusLogMapper, bookingMapper);
    }

    @Test
    void editShouldRejectStatusChanges() {
        Room room = room(1L, "A101", "AVAILABLE");
        stubRoomLookups(room);
        when(roomMapper.selectByIdForUpdate(1L)).thenReturn(room);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> roomService.update(1L, request("A101", "CLEANING")));

        assertTrue(exception.getMessage().contains("房间调度"));
        verify(roomMapper, never()).updateById(any(Room.class));
    }

    @Test
    void editShouldRejectIdentityChangesWhenBookingsExist() {
        Room room = room(1L, "A101", "AVAILABLE");
        stubRoomLookups(room);
        when(roomMapper.selectByIdForUpdate(1L)).thenReturn(room);
        when(bookingMapper.selectCount(any())).thenReturn(1L);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> roomService.update(1L, request("A102", "AVAILABLE")));

        assertTrue(exception.getMessage().contains("已有预订记录"));
        verify(roomMapper, never()).updateById(any(Room.class));
    }

    private void stubRoomLookups(Room room) {
        Property property = new Property();
        property.setId(room.getPropertyId());
        property.setStatus("ACTIVE");
        RoomType roomType = new RoomType();
        roomType.setId(room.getRoomTypeId());
        roomType.setPropertyId(room.getPropertyId());
        roomType.setStatus("ACTIVE");
        when(propertyMapper.selectById(1L)).thenReturn(property);
        when(roomTypeMapper.selectById(1L)).thenReturn(roomType);
        when(roomMapper.selectCount(any())).thenReturn(0L);
    }

    private Room room(Long id, String roomNo, String status) {
        Room room = new Room();
        room.setId(id);
        room.setPropertyId(1L);
        room.setRoomTypeId(1L);
        room.setRoomNo(roomNo);
        room.setStatus(status);
        return room;
    }

    private RoomService.RoomRequest request(String roomNo, String status) {
        return new RoomService.RoomRequest(1L, 1L, roomNo, 1, status, "测试房间");
    }
}
