-- 骑行订单并发唯一约束升级脚本（手工执行，与 OpsSchemaInitializer 幂等等价）
-- 数据库：bike_db，MySQL 8
-- 目标：在数据库层保证同一用户最多只有一条「骑行中(status=0)」订单，
--       消除应用层 selectCount 与 insert 之间的并发窗口。

USE bike_db;

-- 1. 生成列：status=0 时取 user_id，其余状态为 NULL。
--    利用 MySQL 唯一索引允许多个 NULL 的特性，实现对「进行中订单」的条件唯一约束。
ALTER TABLE ride_order
    ADD COLUMN active_user_id BIGINT
    GENERATED ALWAYS AS (CASE WHEN status = 0 THEN user_id ELSE NULL END) STORED
    COMMENT '生成列：骑行中订单取 user_id，用于条件唯一约束';

-- 2. 唯一索引：同一用户 active_user_id 只能出现一次（即最多一条骑行中订单）。
CREATE UNIQUE INDEX uk_ride_active_user ON ride_order (active_user_id);

-- 说明：执行前请确认 ride_order 中不存在同一用户多条 status=0 的脏数据，否则建索引会失败。
-- 清理示例（按需）：先结清或取消多余的在途订单再执行本脚本。
