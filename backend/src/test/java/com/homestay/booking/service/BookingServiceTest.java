package com.homestay.booking.service;

import com.homestay.booking.entity.Booking;
import com.homestay.booking.mapper.BookingMapper;
import com.homestay.customer.entity.Customer;
import com.homestay.customer.mapper.CustomerMapper;
import com.homestay.property.entity.Property;
import com.homestay.property.entity.Room;
import com.homestay.property.entity.RoomType;
import com.homestay.property.mapper.PropertyMapper;
import com.homestay.property.mapper.RoomMapper;
import com.homestay.property.mapper.RoomTypeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingMapper bookingMapper;
    @Mock
    private PropertyMapper propertyMapper;
    @Mock
    private RoomMapper roomMapper;
    @Mock
    private RoomTypeMapper roomTypeMapper;
    @Mock
    private CustomerMapper customerMapper;

    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService(
                bookingMapper, propertyMapper, roomMapper, roomTypeMapper, customerMapper);
    }

    @Test
    void movingBookingShouldReleaseOldRoomAndReserveNewRoom() {
        Booking booking = confirmedBooking(1L, 1L);
        Room oldRoom = room(1L, "RESERVED");
        Room newRoom = room(2L, "AVAILABLE");
        stubUpdateDependencies(booking, oldRoom, newRoom);

        Booking updated = bookingService.update(1L, request(2L));

        assertEquals(2L, updated.getRoomId());
        ArgumentCaptor<Room> captor = ArgumentCaptor.forClass(Room.class);
        verify(roomMapper, times(2)).updateById(captor.capture());
        List<Room> rooms = captor.getAllValues();
        assertEquals("AVAILABLE", findRoom(rooms, 1L).getStatus());
        assertEquals("RESERVED", findRoom(rooms, 2L).getStatus());
    }

    @Test
    void movingBookingShouldKeepOldRoomReservedWhenAnotherBookingExists() {
        Booking booking = confirmedBooking(1L, 1L);
        Room oldRoom = room(1L, "RESERVED");
        Room newRoom = room(2L, "AVAILABLE");
        stubUpdateDependencies(booking, oldRoom, newRoom);
        when(bookingMapper.selectCount(any())).thenReturn(0L, 1L);

        bookingService.update(1L, request(2L));

        ArgumentCaptor<Room> captor = ArgumentCaptor.forClass(Room.class);
        verify(roomMapper, times(1)).updateById(captor.capture());
        assertEquals("RESERVED", captor.getValue().getStatus());
        assertEquals(2L, captor.getValue().getId());
    }

    @Test
    void editingSameBookingShouldReserveAvailableRoom() {
        Booking booking = confirmedBooking(1L, 1L);
        Room room = room(1L, "AVAILABLE");
        stubUpdateDependencies(booking, room, room);

        bookingService.update(1L, request(1L));

        ArgumentCaptor<Room> captor = ArgumentCaptor.forClass(Room.class);
        verify(roomMapper).updateById(captor.capture());
        assertEquals("RESERVED", captor.getValue().getStatus());
    }

    private void stubUpdateDependencies(Booking booking, Room oldRoom, Room newRoom) {
        Property property = new Property();
        property.setId(1L);
        property.setStatus("ACTIVE");
        RoomType roomType = new RoomType();
        roomType.setId(newRoom.getId());
        roomType.setPropertyId(1L);
        roomType.setStatus("ACTIVE");
        roomType.setCapacity(2);
        roomType.setBasePrice(new BigDecimal("300.00"));
        Customer customer = new Customer();
        customer.setId(1L);

        when(bookingMapper.selectById(1L)).thenReturn(booking);
        when(roomMapper.selectByIdForUpdate(1L)).thenReturn(oldRoom);
        lenient().when(roomMapper.selectByIdForUpdate(2L)).thenReturn(newRoom);
        when(propertyMapper.selectById(1L)).thenReturn(property);
        when(roomTypeMapper.selectById(newRoom.getId())).thenReturn(roomType);
        when(customerMapper.selectById(1L)).thenReturn(customer);
        when(bookingMapper.selectCount(any())).thenReturn(0L);
    }

    private Booking confirmedBooking(Long id, Long roomId) {
        Booking booking = new Booking();
        booking.setId(id);
        booking.setRoomId(roomId);
        booking.setCustomerId(1L);
        booking.setStatus("CONFIRMED");
        booking.setCheckInDate(LocalDate.now().plusDays(10));
        booking.setCheckOutDate(LocalDate.now().plusDays(12));
        return booking;
    }

    private Room room(Long id, String status) {
        Room room = new Room();
        room.setId(id);
        room.setPropertyId(1L);
        room.setRoomTypeId(id);
        room.setStatus(status);
        return room;
    }

    private BookingService.BookingRequest request(Long roomId) {
        return new BookingService.BookingRequest(
                1L, roomId, 1L, LocalDate.now().plusDays(10),
                LocalDate.now().plusDays(12), 2, "测试换房");
    }

    private Room findRoom(List<Room> rooms, Long id) {
        return rooms.stream().filter(room -> room.getId().equals(id)).findFirst().orElseThrow();
    }
}


