-- 校园身份认证升级脚本（手工执行，与 CampusIdentitySchemaInitializer 幂等等价）
-- 数据库：bike_db

-- 1. sys_user 增加校园身份字段
ALTER TABLE sys_user ADD COLUMN campus_auth_status VARCHAR(16) NULL COMMENT '校园身份认证状态 UNVERIFIED/VERIFIED';
ALTER TABLE sys_user ADD COLUMN campus_type VARCHAR(16) NULL COMMENT '校园身份类型 STUDENT/TEACHER';
ALTER TABLE sys_user ADD COLUMN campus_no VARCHAR(32) NULL COMMENT '学号或工号';
ALTER TABLE sys_user ADD COLUMN campus_name VARCHAR(50) NULL COMMENT '认证时匹配到的真实姓名';
ALTER TABLE sys_user ADD COLUMN campus_verified_at DATETIME NULL COMMENT '校园身份认证通过时间';

-- 2. 校园人员信息表（演示模拟数据）
CREATE TABLE IF NOT EXISTS campus_person (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(50) NOT NULL COMMENT '姓名',
  campus_no VARCHAR(32) NOT NULL COMMENT '学号或工号',
  campus_type VARCHAR(16) NOT NULL COMMENT '身份类型 STUDENT/TEACHER',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否有效 1是 0否',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_campus_person_no (campus_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='校园人员信息表（演示模拟数据）';

-- 3. 演示人员数据（按需替换为自己的测试信息）
INSERT INTO campus_person (name, campus_no, campus_type, enabled)
SELECT '演示学生一', '202309512120', 'STUDENT', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM campus_person WHERE campus_no = '202309512120');
INSERT INTO campus_person (name, campus_no, campus_type, enabled)
SELECT '演示学生二', '20230001', 'STUDENT', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM campus_person WHERE campus_no = '20230001');
INSERT INTO campus_person (name, campus_no, campus_type, enabled)
SELECT '演示学生三', '20230002', 'STUDENT', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM campus_person WHERE campus_no = '20230002');
INSERT INTO campus_person (name, campus_no, campus_type, enabled)
SELECT '演示教师一', 'T20230001', 'TEACHER', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM campus_person WHERE campus_no = 'T20230001');
INSERT INTO campus_person (name, campus_no, campus_type, enabled)
SELECT '演示教师二', 'T20230002', 'TEACHER', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM campus_person WHERE campus_no = 'T20230002');

-- 4. 历史用户统一为未认证（新注册默认即 UNVERIFIED）
UPDATE sys_user SET campus_auth_status = 'UNVERIFIED' WHERE campus_auth_status IS NULL;
