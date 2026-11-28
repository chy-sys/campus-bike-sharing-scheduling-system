-- 毕设增强功能迁移脚本：虚拟钱包、订单申诉、电子围栏、工单升级、智能调度
-- 可重复执行：使用 information_schema 判断列是否存在后再 ALTER

USE bike_db;

DROP PROCEDURE IF EXISTS add_col_if_missing;
DELIMITER //
CREATE PROCEDURE add_col_if_missing(IN tbl VARCHAR(64), IN col VARCHAR(64), IN definition VARCHAR(500))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl AND COLUMN_NAME = col) THEN
        SET @sql = CONCAT('ALTER TABLE ', tbl, ' ADD COLUMN ', col, ' ', definition);
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END//
DELIMITER ;

CALL add_col_if_missing('station', 'fence_radius', "INT NULL DEFAULT 100 COMMENT '还车围栏半径（米）'");
CALL add_col_if_missing('repair_order', 'priority_level', "INT NULL DEFAULT 1 COMMENT '1一般 2紧急'");
CALL add_col_if_missing('repair_order', 'deadline_at', 'DATETIME NULL COMMENT \'处理截止时间\'');
CALL add_col_if_missing('repair_order', 'auto_assigned', "INT NULL DEFAULT 0 COMMENT '是否自动派单 0否 1是'");
CALL add_col_if_missing('repair_order', 'rating_score', 'INT NULL COMMENT \'用户评分1-5\'');
CALL add_col_if_missing('repair_order', 'rating_comment', 'VARCHAR(500) NULL COMMENT \'用户评价\'');
CALL add_col_if_missing('dispatch_task', 'source', "VARCHAR(20) NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/GREEDY/TIDAL/DYNAMIC'");
CALL add_col_if_missing('dispatch_task', 'route', 'TEXT NULL COMMENT \'运维路线（站点ID逗号分隔）\'');

DROP PROCEDURE IF EXISTS add_col_if_missing;

CREATE TABLE IF NOT EXISTS wallet_transaction (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL COMMENT 'RECHARGE充值 PAY消费 REFUND退款 FINE违停扣费',
    amount DECIMAL(10,2) NOT NULL COMMENT '金额，正数为入账，负数为出账',
    balance_after DECIMAL(10,2) NOT NULL,
    biz_no VARCHAR(64) NOT NULL COMMENT '业务流水号，唯一幂等',
    order_id BIGINT NULL,
    remark VARCHAR(200) NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_wallet_biz_no (biz_no),
    KEY idx_wallet_user (user_id),
    KEY idx_wallet_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='虚拟钱包流水';

CREATE TABLE IF NOT EXISTS order_appeal (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status INT NOT NULL DEFAULT 0 COMMENT '0待处理 1已通过 2已驳回',
    handle_result VARCHAR(500) NULL,
    handler_id BIGINT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_appeal_order (order_id),
    KEY idx_appeal_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='骑行订单申诉';

CREATE TABLE IF NOT EXISTS no_parking_zone (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    latitude DECIMAL(10,7) NOT NULL,
    radius INT NOT NULL DEFAULT 50 COMMENT '禁停半径（米）',
    fine_amount DECIMAL(10,2) NOT NULL DEFAULT 2.00 COMMENT '违停扣费金额',
    enabled INT NOT NULL DEFAULT 1,
    remark VARCHAR(200) NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='禁停区配置';

CREATE TABLE IF NOT EXISTS demand_forecast (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    station_id BIGINT NOT NULL,
    hour_slot INT NOT NULL COMMENT '0-23小时段',
    avg_orders DECIMAL(10,2) NOT NULL DEFAULT 0,
    peak_level INT NOT NULL DEFAULT 0 COMMENT '0低 1平 2高',
    forecast_date DATE NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_forecast_station_hour (station_id, hour_slot)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站点需求预测';

CREATE TABLE IF NOT EXISTS tidal_plan (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    plan_name VARCHAR(100) NOT NULL,
    time_window VARCHAR(50) NOT NULL COMMENT '如 07:30-09:00',
    from_station_id BIGINT NOT NULL,
    to_station_id BIGINT NOT NULL,
    bike_count INT NOT NULL,
    status INT NOT NULL DEFAULT 0 COMMENT '0待执行 1已执行 2已取消',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='潮汐调度预案';

-- 演示种子数据：初始余额流水 + 禁停区
UPDATE sys_user SET balance = 100.00
WHERE phone IN ('13800000001', '13800000002', '13800000003') AND (balance IS NULL OR balance < 100);

INSERT INTO wallet_transaction (user_id, type, amount, balance_after, biz_no, remark)
SELECT u.id, 'RECHARGE', 100.00, 100.00, CONCAT('INIT_RECHARGE_', u.phone), '初始演示余额'
FROM sys_user u
WHERE u.phone IN ('13800000001', '13800000002', '13800000003')
  AND NOT EXISTS (SELECT 1 FROM wallet_transaction wt WHERE wt.biz_no = CONCAT('INIT_RECHARGE_', u.phone));

INSERT INTO no_parking_zone (name, longitude, latitude, radius, fine_amount, enabled, remark)
SELECT '图书馆正门禁停区', 108.2913000, 22.8442000, 40, 2.00, 1, '演示禁停区：图书馆主入口'
WHERE NOT EXISTS (SELECT 1 FROM no_parking_zone WHERE name = '图书馆正门禁停区');
