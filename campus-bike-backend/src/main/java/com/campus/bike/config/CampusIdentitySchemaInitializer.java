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
 * 校园身份认证相关表结构与模拟数据的幂等初始化。
 * <p>
 * 项目无 Flyway，这里在启动时补充 sys_user 校园身份字段、campus_person 人员表、
 * 唯一索引与演示人员数据，避免演示环境少执行 SQL 导致认证无法进行。
 */
@Component
@Order(1)
public class CampusIdentitySchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CampusIdentitySchemaInitializer.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            addUserCampusColumns();
            createCampusPersonTable();
            addCampusNoUniqueIndex();
            seedCampusPersons();
            defaultUnverifiedUsers();
        } catch (Exception e) {
            log.error("校园身份认证表初始化失败，请手动执行 src/main/resources/db/upgrade_v4.sql", e);
        }
    }

    private void addUserCampusColumns() {
        addColumnIfMissing("sys_user", "campus_auth_status",
                "VARCHAR(16) NULL COMMENT '校园身份认证状态 UNVERIFIED/VERIFIED'");
        addColumnIfMissing("sys_user", "campus_type",
                "VARCHAR(16) NULL COMMENT '校园身份类型 STUDENT/TEACHER'");
        addColumnIfMissing("sys_user", "campus_no",
                "VARCHAR(32) NULL COMMENT '学号或工号'");
        addColumnIfMissing("sys_user", "campus_name",
                "VARCHAR(50) NULL COMMENT '认证时匹配到的真实姓名'");
        addColumnIfMissing("sys_user", "campus_verified_at",
                "DATETIME NULL COMMENT '校园身份认证通过时间'");
    }

    private void createCampusPersonTable() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS campus_person ("
                + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                + "name VARCHAR(50) NOT NULL COMMENT '姓名',"
                + "campus_no VARCHAR(32) NOT NULL COMMENT '学号或工号',"
                + "campus_type VARCHAR(16) NOT NULL COMMENT '身份类型 STUDENT/TEACHER',"
                + "enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否有效 1是 0否',"
                + "create_time DATETIME DEFAULT CURRENT_TIMESTAMP,"
                + "update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                + "UNIQUE KEY uk_campus_person_no (campus_no)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='校园人员信息表（演示模拟数据）'");
    }

    private void addCampusNoUniqueIndex() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.STATISTICS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND INDEX_NAME = 'uk_sys_user_campus_no'",
                Integer.class);
        if (count != null && count > 0) {
            return;
        }
        // 已存在重复学号/工号时才可能失败，此时由上层捕获并记录日志
        jdbcTemplate.execute("ALTER TABLE sys_user ADD UNIQUE KEY uk_sys_user_campus_no (campus_no)");
        log.info("已补充 sys_user.campus_no 唯一索引");
    }

    private void seedCampusPersons() {
        insertPersonIfMissing("演示学生一", "202309512120", "STUDENT");
        insertPersonIfMissing("演示学生二", "20230001", "STUDENT");
        insertPersonIfMissing("演示学生三", "20230002", "STUDENT");
        insertPersonIfMissing("演示教师一", "T20230001", "TEACHER");
        insertPersonIfMissing("演示教师二", "T20230002", "TEACHER");
    }

    private void insertPersonIfMissing(String name, String campusNo, String campusType) {
        jdbcTemplate.update("INSERT INTO campus_person (name, campus_no, campus_type, enabled) "
                + "SELECT ?, ?, ?, 1 FROM DUAL "
                + "WHERE NOT EXISTS (SELECT 1 FROM campus_person WHERE campus_no = ?)",
                name, campusNo, campusType, campusNo);
    }

    private void defaultUnverifiedUsers() {
        jdbcTemplate.update("UPDATE sys_user SET campus_auth_status = 'UNVERIFIED' "
                + "WHERE campus_auth_status IS NULL");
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
        log.info("已补充校园身份字段：{}.{}", table, column);
    }
}
