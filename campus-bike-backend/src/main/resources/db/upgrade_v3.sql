-- 计费规则可配置化 + 订单待支付闭环
-- 执行环境：MySQL 8，数据库 bike_db
-- 说明：后端启动时会自动执行同样的幂等 DDL（BillingSchemaInitializer），
--       本脚本用于手动初始化或论文附录。

USE bike_db;

CREATE TABLE IF NOT EXISTS bike_pricing_rule (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    rule_name VARCHAR(64) NOT NULL DEFAULT '默认计费规则',
    base_price DECIMAL(10,2) NOT NULL DEFAULT 1.50 COMMENT '起步价（元）',
    base_minutes INT NOT NULL DEFAULT 30 COMMENT '起步价包含分钟数',
    unit_price DECIMAL(10,2) NOT NULL DEFAULT 1.00 COMMENT '超出后每单位加价（元）',
    unit_minutes INT NOT NULL DEFAULT 15 COMMENT '每单位分钟数',
    dispatch_fee DECIMAL(10,2) NOT NULL DEFAULT 5.00 COMMENT '围栏外还车调度费（元）',
    cap_price DECIMAL(10,2) NOT NULL DEFAULT 20.00 COMMENT '单次骑行费封顶价（元）',
    active TINYINT NOT NULL DEFAULT 1 COMMENT '是否生效 0否 1是',
    remark VARCHAR(255) NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='骑行计费规则（唯一生效版本）';

INSERT INTO bike_pricing_rule
    (rule_name, base_price, base_minutes, unit_price, unit_minutes, dispatch_fee, cap_price, active, remark)
SELECT '默认计费规则', 1.50, 30, 1.00, 15, 5.00, 20.00, 1, '1.5 元 / 30 分钟，超出每 15 分钟 1 元'
WHERE NOT EXISTS (SELECT 1 FROM bike_pricing_rule);

-- 订单计费快照与待支付状态字段（status=3 表示待支付）
-- 若提示列已存在，可忽略该条后继续执行下一条
ALTER TABLE ride_order
    ADD COLUMN base_amount DECIMAL(10,2) NULL COMMENT '起步价金额',
    ADD COLUMN extra_amount DECIMAL(10,2) NULL COMMENT '超时费',
    ADD COLUMN cap_discount DECIMAL(10,2) NULL COMMENT '封顶减免金额',
    ADD COLUMN dispatch_amount DECIMAL(10,2) NULL COMMENT '调度费',
    ADD COLUMN billing_rule VARCHAR(1000) NULL COMMENT '计费规则快照（JSON），改价后历史账单仍可回溯',
    ADD COLUMN pay_time DATETIME NULL COMMENT '支付时间，待支付订单为空';

-- 改价示例（只改这一处，小程序页面文案与后端扣款同时生效）：
-- UPDATE bike_pricing_rule SET base_price = 2.00, base_minutes = 30,
--     unit_price = 1.00, unit_minutes = 15, dispatch_fee = 5.00, cap_price = 20.00
-- WHERE active = 1;
