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
 * 计费规则表与订单计费快照字段的自动迁移。
 * <p>
 * 项目无 Flyway 等迁移工具，这里在启动时做幂等 DDL，
 * 避免演示环境少执行一次 SQL 就出现「页面能开、结算报错」的事故。
 */
@Component
@Order(1)
public class BillingSchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BillingSchemaInitializer.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            createPricingRuleTable();
            seedDefaultRule();
            addOrderBillingColumns();
            addOrderUnlockColumns();
        } catch (Exception e) {
            log.error("计费规则表初始化失败，请手动执行 src/main/resources/db/upgrade_v3.sql", e);
        }
    }

    private void createPricingRuleTable() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS bike_pricing_rule ("
                + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                + "rule_name VARCHAR(64) NOT NULL DEFAULT '默认计费规则',"
                + "base_price DECIMAL(10,2) NOT NULL DEFAULT 1.50 COMMENT '起步价（元）',"
                + "base_minutes INT NOT NULL DEFAULT 30 COMMENT '起步价包含分钟数',"
                + "unit_price DECIMAL(10,2) NOT NULL DEFAULT 1.00 COMMENT '超出后每单位加价（元）',"
                + "unit_minutes INT NOT NULL DEFAULT 15 COMMENT '每单位分钟数',"
                + "dispatch_fee DECIMAL(10,2) NOT NULL DEFAULT 5.00 COMMENT '禁停区还车调度费（元）',"
                + "cap_price DECIMAL(10,2) NOT NULL DEFAULT 20.00 COMMENT '单次骑行费封顶价（元）',"
                + "active TINYINT NOT NULL DEFAULT 1 COMMENT '是否生效 0否 1是',"
                + "remark VARCHAR(255) NULL,"
                + "create_time DATETIME DEFAULT CURRENT_TIMESTAMP,"
                + "update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='骑行计费规则（唯一生效版本）'");
    }

    private void seedDefaultRule() {
        jdbcTemplate.execute("INSERT INTO bike_pricing_rule "
                + "(rule_name, base_price, base_minutes, unit_price, unit_minutes, dispatch_fee, cap_price, active, remark) "
                + "SELECT '默认计费规则', 1.50, 30, 1.00, 15, 5.00, 20.00, 1, '1.5 元 / 30 分钟，超出每 15 分钟 1 元' "
                + "WHERE NOT EXISTS (SELECT 1 FROM bike_pricing_rule)");
    }

    private void addOrderBillingColumns() {
        addColumnIfMissing("ride_order", "base_amount",
                "DECIMAL(10,2) NULL COMMENT '起步价金额'");
        addColumnIfMissing("ride_order", "extra_amount",
                "DECIMAL(10,2) NULL COMMENT '超时费'");
        addColumnIfMissing("ride_order", "cap_discount",
                "DECIMAL(10,2) NULL COMMENT '封顶减免金额'");
        addColumnIfMissing("ride_order", "dispatch_amount",
                "DECIMAL(10,2) NULL COMMENT '调度费'");
        addColumnIfMissing("ride_order", "billing_rule",
                "VARCHAR(1000) NULL COMMENT '计费规则快照（JSON），改价后历史账单仍可回溯'");
        addColumnIfMissing("ride_order", "pay_time",
                "DATETIME NULL COMMENT '支付时间，待支付订单为空'");
    }

    private void addOrderUnlockColumns() {
        addColumnIfMissing("ride_order", "unlock_type",
                "INT NULL COMMENT '开锁方式：1扫码 2手选'");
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
        log.info("已补充计费字段：{}.{}", table, column);
    }
}
