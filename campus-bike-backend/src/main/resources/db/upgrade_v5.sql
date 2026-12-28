-- 运维增强升级脚本（手工执行，与 OpsSchemaInitializer 幂等等价）
-- 数据库：bike_db

-- 1. bike 表增加调度预占字段：非空表示该车已被某调度任务预占
ALTER TABLE bike ADD COLUMN reserved_task_id BIGINT NULL COMMENT '预占的调度任务ID，空表示未被预占';

-- 2. 开锁频控表：以用户为粒度记录最近一次开锁时间，重启不失效
CREATE TABLE IF NOT EXISTS unlock_rate_limit (
  user_id BIGINT PRIMARY KEY COMMENT '用户ID',
  last_unlock_time DATETIME NOT NULL COMMENT '最近一次开锁时间',
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='开锁频控表（60秒内同一用户最多开锁一次）';

-- 3. 运维在线时长埋点表：每人每天一条，心跳时累加在线秒数
CREATE TABLE IF NOT EXISTS staff_online_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '运维人员用户ID',
  online_date DATE NOT NULL COMMENT '在线日期',
  last_active_time DATETIME NULL COMMENT '最近活跃时间',
  online_seconds INT NOT NULL DEFAULT 0 COMMENT '当日累计在线秒数',
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_staff_online_date (user_id, online_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运维人员在线时长埋点表';
