package com.campus.bike.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 运维增强相关表结构的幂等初始化：车辆调度预占字段、开锁频控表、运维在线时长埋点表。
 * <p>
 * 项目无 Flyway，这里在启动时做幂等 DDL，避免演示环境少执行 SQL 就出现功能缺失。
 * 手工执行备选脚本见 src/main/resources/db/upgrade_v5.sql。
 */
@Component
@Order(1)
public class OpsSchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OpsSchemaInitializer.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            addBikeReserveColumn();
            addStaffLocationColumns();
            createUnlockRateLimitTable();
            createStaffOnlineLogTable();
            addRideActiveUserConstraint();
        } catch (Exception e) {
            log.error("运维增强表初始化失败，请手动执行 src/main/resources/db/upgrade_v5.sql 与 upgrade_v6.sql", e);
        }
    }

    /** bike 表增加预占任务字段：非空表示该车已被某调度任务预占 */
    private void addBikeReserveColumn() {
        addColumnIfMissing("bike", "reserved_task_id",
                "BIGINT NULL COMMENT '预占的调度任务ID，空表示未被预占'");
    }

    /** sys_user 表增加运维定位与技能字段：心跳上报定位，供就近派单 */
    private void addStaffLocationColumns() {
        addColumnIfMissing("sys_user", "longitude",
                "DECIMAL(10,6) NULL COMMENT '运维当前定位经度'");
        addColumnIfMissing("sys_user", "latitude",
                "DECIMAL(10,6) NULL COMMENT '运维当前定位纬度'");
        addColumnIfMissing("sys_user", "skill_tags",
                "VARCHAR(64) NULL COMMENT '运维技能标签：逗号分隔的故障类型，空表示全能'");
    }

    /** 开锁频控表：以用户为粒度记录最近一次开锁时间，重启不失效 */
    private void createUnlockRateLimitTable() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS unlock_rate_limit ("
                + "user_id BIGINT PRIMARY KEY COMMENT '用户ID',"
                + "last_unlock_time DATETIME NOT NULL COMMENT '最近一次开锁时间',"
                + "update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='开锁频控表（60秒内同一用户最多开锁一次）'");
    }

    /** 运维在线时长埋点表：每人每天一条，心跳时累加在线秒数 */
    private void createStaffOnlineLogTable() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS staff_online_log ("
                + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                + "user_id BIGINT NOT NULL COMMENT '运维人员用户ID',"
                + "online_date DATE NOT NULL COMMENT '在线日期',"
                + "last_active_time DATETIME NULL COMMENT '最近活跃时间',"
                + "online_seconds INT NOT NULL DEFAULT 0 COMMENT '当日累计在线秒数',"
                + "update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                + "UNIQUE KEY uk_staff_online_date (user_id, online_date)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运维人员在线时长埋点表'");
    }

    /**
     * 骑行中订单条件唯一约束：生成列 active_user_id（status=0 时取 user_id，否则 NULL）+ 唯一索引。
     * MySQL 唯一索引允许多个 NULL，从而只约束「进行中」订单，历史订单不受影响。
     */
    private void addRideActiveUserConstraint() {
        addColumnIfMissing("ride_order", "active_user_id",
                "BIGINT GENERATED ALWAYS AS (CASE WHEN status = 0 THEN user_id ELSE NULL END) STORED "
                        + "COMMENT '生成列：骑行中订单取 user_id，用于条件唯一约束'");

        Integer idx = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.STATISTICS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ride_order' "
                        + "AND INDEX_NAME = 'uk_ride_active_user'",
                Integer.class);
        if (idx != null && idx > 0) {
            return;
        }
        jdbcTemplate.execute("CREATE UNIQUE INDEX uk_ride_active_user ON ride_order (active_user_id)");
        log.info("已补充唯一索引：ride_order.uk_ride_active_user");
    }

    private void addColumnIfMissing(String table, String column, String definition) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Integer.class, table, column);
        if (count != null && count > 0) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        log.info("已补充字段：{}.{}", table, column);
    }
}
