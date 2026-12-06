package com.homestay.guest;

import com.homestay.booking.mapper.BookingMapper;
import com.homestay.customer.entity.Customer;
import com.homestay.customer.mapper.CustomerMapper;
import com.homestay.system.entity.SysUser;
import com.homestay.system.mapper.LoginSessionMapper;
import com.homestay.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuestAccountServiceTest {

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private CustomerMapper customerMapper;
    @Mock
    private BookingMapper bookingMapper;
    @Mock
    private LoginSessionMapper loginSessionMapper;
    @Mock
    private PasswordEncoder passwordEncoder;

    private GuestAccountService guestAccountService;

    @BeforeEach
    void setUp() {
        guestAccountService = new GuestAccountService(
                userMapper, customerMapper, bookingMapper, loginSessionMapper, passwordEncoder);
    }

    @Test
    void bindingExistingCustomerShouldCreateGuestAndLinkCustomer() {
        Customer customer = new Customer();
        customer.setId(12L);
        customer.setName("已有客户");
        customer.setPhone("13900009999");
        when(customerMapper.selectById(12L)).thenReturn(customer);
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("Bind@123")).thenReturn("encoded");
        doAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(20L);
            return 1;
        }).when(userMapper).insert(any(SysUser.class));

        guestAccountService.createForCustomer(
                new GuestAccountService.BindCustomerRequest(12L, "Bind@123"));

        assertEquals(20L, customer.getUserId());
        verify(customerMapper).updateById(customer);
    }
}
