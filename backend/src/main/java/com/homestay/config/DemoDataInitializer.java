package com.homestay.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        migrateRawPasswords();
        refreshRelativeDemoData();
    }

    private void migrateRawPasswords() {
        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "SELECT id, password FROM sys_user WHERE password NOT LIKE '$2%'");
        for (Map<String, Object> user : users) {
            Long id = ((Number) user.get("id")).longValue();
            String rawPassword = String.valueOf(user.get("password"));
            jdbcTemplate.update("UPDATE sys_user SET password = ? WHERE id = ?",
                    passwordEncoder.encode(rawPassword), id);
        }
    }

    private void refreshRelativeDemoData() {
        List<DemoBooking> bookings = List.of(
                new DemoBooking("BK202611190001", 0, 2, null),
                new DemoBooking("BK202611190002", 1, 3, null),
                new DemoBooking("BK202611190003", 2, 4, null),
                new DemoBooking("BK202611180004", -2, -1, null),
                new DemoBooking("DEMO-D13-A", -14, -13, -13),
                new DemoBooking("DEMO-D13-B", -14, -13, -13),
                new DemoBooking("DEMO-D12-A", -13, -12, -12),
                new DemoBooking("DEMO-D12-B", -13, -12, -12),
                new DemoBooking("DEMO-D11-A", -12, -11, -11),
                new DemoBooking("DEMO-D10-A", -11, -10, -10),
                new DemoBooking("DEMO-D10-B", -11, -10, -10),
                new DemoBooking("DEMO-D9-A", -10, -9, -9),
                new DemoBooking("DEMO-D8-A", -9, -8, -8),
                new DemoBooking("DEMO-D8-B", -9, -8, -8),
                new DemoBooking("DEMO-D7-A", -8, -7, -7),
                new DemoBooking("DEMO-D6-A", -7, -6, -6),
                new DemoBooking("DEMO-D6-B", -7, -6, -6),
                new DemoBooking("DEMO-D5-A", -6, -5, -5),
                new DemoBooking("DEMO-D4-A", -5, -4, -4),
                new DemoBooking("DEMO-D4-B", -5, -4, -4),
                new DemoBooking("DEMO-D3-A", -4, -3, -3),
                new DemoBooking("DEMO-D2-A", -3, -2, -2),
                new DemoBooking("DEMO-D2-B", -3, -2, -2),
                new DemoBooking("DEMO-D1-A", -2, -1, -1),
                new DemoBooking("DEMO-D0-A", 0, 2, 0),
                new DemoBooking("DEMO-D0-B", 1, 2, 0),
                new DemoBooking("DEMO-GUEST-01", 5, 7, 0)
        );
        for (DemoBooking booking : bookings) {
            jdbcTemplate.update(
                    "UPDATE booking " +
                            "SET check_in_date = DATE_ADD(CURDATE(), INTERVAL ? DAY), " +
                            "check_out_date = DATE_ADD(CURDATE(), INTERVAL ? DAY), " +
                            "created_at = CASE WHEN ? IS NULL THEN created_at " +
                            "ELSE DATE_ADD(NOW(), INTERVAL ? DAY) END, " +
                            "updated_at = NOW() " +
                            "WHERE booking_no = ?",
                    booking.checkInOffset(), booking.checkOutOffset(),
                    booking.createdAtOffset(),
                    booking.createdAtOffset() == null ? 0 : booking.createdAtOffset(),
                    booking.bookingNo());
        }

        jdbcTemplate.update(
                "UPDATE employee_schedule " +
                        "SET work_date = CASE id " +
                        "WHEN 1 THEN CURDATE() " +
                        "WHEN 2 THEN CURDATE() " +
                        "WHEN 3 THEN DATE_ADD(CURDATE(), INTERVAL 1 DAY) " +
                        "WHEN 4 THEN DATE_ADD(CURDATE(), INTERVAL 2 DAY) " +
                        "ELSE work_date END " +
                        "WHERE id IN (1, 2, 3, 4)");
    }

    private record DemoBooking(
            String bookingNo,
            int checkInOffset,
            int checkOutOffset,
            Integer createdAtOffset
    ) {
    }
}
