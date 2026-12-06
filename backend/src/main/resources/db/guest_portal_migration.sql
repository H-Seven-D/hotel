USE homestay_booking;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'login_session' AND COLUMN_NAME = 'role'
);
SET @sql = IF(@column_exists = 0, 'ALTER TABLE login_session ADD COLUMN role VARCHAR(20) NULL AFTER real_name', 'SELECT 1');
PREPARE migration_stmt FROM @sql;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

UPDATE login_session session_record
JOIN sys_user account ON account.id = session_record.user_id
SET session_record.role = account.role
WHERE session_record.role IS NULL;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'customer' AND COLUMN_NAME = 'user_id'
);
SET @sql = IF(@column_exists = 0, 'ALTER TABLE customer ADD COLUMN user_id BIGINT NULL AFTER phone', 'SELECT 1');
PREPARE migration_stmt FROM @sql;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @index_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'customer' AND INDEX_NAME = 'uk_customer_user'
);
SET @sql = IF(@index_exists = 0, 'ALTER TABLE customer ADD UNIQUE INDEX uk_customer_user (user_id)', 'SELECT 1');
PREPARE migration_stmt FROM @sql;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'booking' AND COLUMN_NAME = 'source'
);
SET @sql = IF(@column_exists = 0, 'ALTER TABLE booking ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT ''STAFF'' AFTER status', 'SELECT 1');
PREPARE migration_stmt FROM @sql;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @index_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'booking' AND INDEX_NAME = 'idx_booking_source'
);
SET @sql = IF(@index_exists = 0, 'ALTER TABLE booking ADD INDEX idx_booking_source (source)', 'SELECT 1');
PREPARE migration_stmt FROM @sql;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;
