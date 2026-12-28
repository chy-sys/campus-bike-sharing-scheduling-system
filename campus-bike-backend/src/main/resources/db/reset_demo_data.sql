-- ============================================================
-- 数据库清洗 + 演示示例数据（用于截图演示）
-- 说明：
--   1. 无外键约束，直接 TRUNCATE 清空业务数据后重灌。
--   2. 所有演示账号密码统一为 123456（BCrypt）。
--   3. 车辆数、站点 current_count、维修车辆状态保持一致。
-- ============================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

TRUNCATE TABLE sys_user;
TRUNCATE TABLE campus_person;
TRUNCATE TABLE station;
TRUNCATE TABLE bike;
TRUNCATE TABLE ride_order;
TRUNCATE TABLE repair_order;
TRUNCATE TABLE dispatch_task;
TRUNCATE TABLE wallet_transaction;
TRUNCATE TABLE order_appeal;
TRUNCATE TABLE demand_forecast;
TRUNCATE TABLE tidal_plan;
TRUNCATE TABLE no_parking_zone;
TRUNCATE TABLE bike_pricing_rule;

SET FOREIGN_KEY_CHECKS = 1;

-- ------------------------------------------------------------
-- 用户（密码均为 123456）
-- ------------------------------------------------------------
INSERT INTO sys_user
(id, username, phone, password, role, status, balance,
 campus_auth_status, campus_type, campus_no, campus_name, campus_verified_at, create_time, update_time)
VALUES
(1, '演示管理员', '13800000001', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 2, 1, 100.00, 'VERIFIED', 'TEACHER', 'T00001',        '演示管理员', NOW(), NOW(), NOW()),
(2, '演示运维一', '13800000002', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 1, 1,  50.00, 'VERIFIED', 'TEACHER', 'T00002',        '演示运维一', NOW(), NOW(), NOW()),
(3, '演示运维二', '13800000003', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 1, 1,  50.00, 'VERIFIED', 'TEACHER', 'T00003',        '演示运维二', NOW(), NOW(), NOW()),
(4, '演示学生一', '13800000011', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 0, 1,  45.00, 'VERIFIED', 'STUDENT', '202309512120',  '演示学生一', NOW(), NOW(), NOW()),
(5, '演示学生二', '13800000012', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 0, 1,  26.00, 'VERIFIED', 'STUDENT', '20230001',      '演示学生二', NOW(), NOW(), NOW()),
(6, '演示学生三', '13800000013', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 0, 1,  18.50, 'VERIFIED', 'STUDENT', '20230002',      '演示学生三', NOW(), NOW(), NOW()),
(7, '演示教师一', '13800000014', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 0, 1,  68.00, 'VERIFIED', 'TEACHER', 'T20230001',     '演示教师一', NOW(), NOW(), NOW()),
(8, '演示学生四', '13800000015', '$2a$10$PYzrG21lGEht9nfK.StjZ.nKB05mKShjMZsowJbFWJMkg8XI.aKEC', 0, 1,   0.00, 'UNVERIFIED', NULL,    NULL,           NULL,     NULL, NOW(), NOW());

-- ------------------------------------------------------------
-- 校园人员信息表
-- ------------------------------------------------------------
INSERT INTO campus_person (name, campus_no, campus_type, enabled, create_time, update_time) VALUES
('演示管理员', 'T00001',       'TEACHER', 1, NOW(), NOW()),
('演示运维一', 'T00002',       'TEACHER', 1, NOW(), NOW()),
('演示运维二', 'T00003',       'TEACHER', 1, NOW(), NOW()),
('演示学生一', '202309512120', 'STUDENT', 1, NOW(), NOW()),
('演示学生二', '20230001',     'STUDENT', 1, NOW(), NOW()),
('演示学生三', '20230002',     'STUDENT', 1, NOW(), NOW()),
('演示教师一', 'T20230001',    'TEACHER', 1, NOW(), NOW()),
('演示学生四', '20230003',     'STUDENT', 1, NOW(), NOW());

-- ------------------------------------------------------------
-- 站点（16 个，current_count 稍后按可用车辆回填）
-- ------------------------------------------------------------
INSERT INTO station (id, name, area, longitude, latitude, capacity, current_count, status, fence_radius, create_time, update_time) VALUES
(1,  '西校园图书馆站',   '教学中心区', 108.2913000, 22.8437000, 30, 0, 1, 100, NOW(), NOW()),
(2,  '综合楼教学站',     '西教学区',   108.2936000, 22.8452000, 25, 0, 1, 100, NOW(), NOW()),
(3,  '西苑食堂站',       '西生活区',   108.2898000, 22.8428000, 20, 0, 1, 100, NOW(), NOW()),
(4,  '西宿舍 1-6 栋站',  '西生活区',   108.2886000, 22.8413000, 30, 0, 1, 100, NOW(), NOW()),
(5,  '西宿舍 7-12 栋站', '西生活区',   108.2873000, 22.8439000, 25, 0, 1, 100, NOW(), NOW()),
(6,  '南门出入口站',     '校门枢纽',   108.2902000, 22.8396000, 20, 0, 1, 100, NOW(), NOW()),
(7,  '东门出入口站',     '校门枢纽',   108.2969000, 22.8433000, 15, 0, 1, 100, NOW(), NOW()),
(8,  '西体育馆站',       '文体区',     108.2943000, 22.8409000, 15, 0, 1, 100, NOW(), NOW()),
(9,  '化工学院站',       '西教学区',   108.2956000, 22.8466000, 20, 0, 1, 100, NOW(), NOW()),
(10, '机械学院站',       '西教学区',   108.2922000, 22.8479000, 20, 0, 1, 100, NOW(), NOW()),
(11, '东校园图书馆站',   '东教学区',   108.2999000, 22.8457000, 20, 0, 1, 100, NOW(), NOW()),
(12, '东宿舍区站',       '东生活区',   108.3022000, 22.8443000, 30, 0, 1, 100, NOW(), NOW()),
(13, '东苑食堂站',       '东生活区',   108.3006000, 22.8436000, 15, 0, 1, 100, NOW(), NOW()),
(14, '农学院站',         '东教学区',   108.3013000, 22.8473000, 20, 0, 1, 100, NOW(), NOW()),
(15, '北门出入口站',     '校门枢纽',   108.2988000, 22.8496000, 15, 0, 1, 100, NOW(), NOW()),
(16, '校医院站',         '配套服务区', 108.2976000, 22.8416000, 10, 0, 1, 100, NOW(), NOW());

-- ------------------------------------------------------------
-- 车辆（187 辆，平峰模拟分布）
-- ------------------------------------------------------------
INSERT INTO bike (id, bikenumber, station_id, battery, status, longitude, latitude, create_time, update_time)
SELECT n,
       CONCAT('BK', LPAD(n, 4, '0')),
       CASE
           WHEN n <= 22  THEN 1
           WHEN n <= 40  THEN 2
           WHEN n <= 51  THEN 3
           WHEN n <= 65  THEN 4
           WHEN n <= 77  THEN 5
           WHEN n <= 86  THEN 6
           WHEN n <= 93  THEN 7
           WHEN n <= 98  THEN 8
           WHEN n <= 113 THEN 9
           WHEN n <= 126 THEN 10
           WHEN n <= 142 THEN 11
           WHEN n <= 155 THEN 12
           WHEN n <= 163 THEN 13
           WHEN n <= 177 THEN 14
           WHEN n <= 183 THEN 15
           ELSE 16
       END,
       60 + (n % 40),
       1,
       0,
       0,
       NOW(),
       NOW()
FROM (
    SELECT a.n + b.n * 10 + c.n * 100 + 1 AS n
    FROM (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
          UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a
    CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
                UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) b
    CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
                UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) c
) seq
WHERE n <= 187;

-- 车辆坐标在所属站点附近做微小偏移，避免全部重合
UPDATE bike b
JOIN station s ON b.station_id = s.id
SET b.longitude = ROUND(s.longitude + (((b.id % 5) - 2) * 0.00005), 6),
    b.latitude  = ROUND(s.latitude  + (((b.id % 3) - 1) * 0.00005), 6);

-- 少量车辆设为故障/维修中，用于工单演示（status: 0故障 1可用 2使用中 3维修中）
UPDATE bike SET status = 0 WHERE id = 18;   -- 故障
UPDATE bike SET status = 3 WHERE id = 3;    -- 维修中

-- 按可用车辆回填各站点当前车辆数
UPDATE station s
SET s.current_count = (SELECT COUNT(*) FROM bike b WHERE b.station_id = s.id AND b.status = 1);

-- ------------------------------------------------------------
-- 计费规则
-- ------------------------------------------------------------
INSERT INTO bike_pricing_rule
(rule_name, base_price, base_minutes, unit_price, unit_minutes, dispatch_fee, cap_price, active, remark, create_time, update_time)
VALUES
('默认计费规则', 1.50, 30, 1.00, 15, 5.00, 20.00, 1, '1.5 元 / 30 分钟，超出每 15 分钟 1 元，单次封顶 20 元', NOW(), NOW());

-- ------------------------------------------------------------
-- 禁停区
-- ------------------------------------------------------------
INSERT INTO no_parking_zone (name, longitude, latitude, radius, fine_amount, enabled, remark, create_time, update_time) VALUES
('图书馆正门消防通道', 108.2913000, 22.8437000, 50, 5.00, 1, '图书馆正门消防通道禁止停放', NOW(), NOW()),
('综合楼南侧人行道',   108.2936000, 22.8452000, 80, 3.00, 1, '综合楼南侧人行道禁止停放',   NOW(), NOW());

-- ------------------------------------------------------------
-- 骑行订单
-- ------------------------------------------------------------
SET @rule_json = '{"basePrice":1.5,"baseMinutes":30,"unitPrice":1.0,"unitMinutes":15,"capPrice":20.0,"dispatchFee":5.0}';

INSERT INTO ride_order
(id, order_no, user_id, bike_id, unlock_type, start_station_id, end_station_id,
 start_time, end_time, duration, amount, base_amount, extra_amount, cap_discount, dispatch_amount,
 billing_rule, pay_time, status, appeal_status, create_time, update_time)
VALUES
(1,  'RO20261228001', 4, 25,  1, 4,  NULL, DATE_SUB(NOW(), INTERVAL 12 MINUTE), NULL, NULL, 0.00, 0.00, 0.00, 0.00, 0.00, NULL, NULL, 0, 0, DATE_SUB(NOW(), INTERVAL 12 MINUTE), NOW()),
(2,  'RO20261227001', 4, 60,  1, 3,  1,    DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY) + INTERVAL 35 MINUTE, 35, 2.50, 1.50, 1.00, 0.00, 0.00, @rule_json, DATE_SUB(NOW(), INTERVAL 1 DAY), 1, 0, DATE_SUB(NOW(), INTERVAL 1 DAY), NOW()),
(3,  'RO20261227002', 5, 70,  1, 9,  10,   DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY) + INTERVAL 22 MINUTE, 22, 1.50, 1.50, 0.00, 0.00, 0.00, @rule_json, DATE_SUB(NOW(), INTERVAL 1 DAY), 1, 2, DATE_SUB(NOW(), INTERVAL 1 DAY), NOW()),
(4,  'RO20261226001', 5, 71,  2, 10, 9,    DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY) + INTERVAL 48 MINUTE, 48, 3.50, 1.50, 2.00, 0.00, 0.00, @rule_json, DATE_SUB(NOW(), INTERVAL 2 DAY), 1, 0, DATE_SUB(NOW(), INTERVAL 2 DAY), NOW()),
(5,  'RO20261226002', 6, 80,  1, 2,  6,    DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY) + INTERVAL 18 MINUTE, 18, 1.50, 1.50, 0.00, 0.00, 0.00, @rule_json, DATE_SUB(NOW(), INTERVAL 2 DAY), 1, 2, DATE_SUB(NOW(), INTERVAL 2 DAY), NOW()),
(6,  'RO20261225001', 6, 81,  1, 6,  2,    DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY) + INTERVAL 60 MINUTE, 60, 3.50, 1.50, 2.00, 0.00, 0.00, @rule_json, NULL, 3, 0, DATE_SUB(NOW(), INTERVAL 3 DAY), NOW()),
(7,  'RO20261225002', 7, 100, 1, 11, 14,   DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY) + INTERVAL 30 MINUTE, 30, 1.50, 1.50, 0.00, 0.00, 5.00, @rule_json, DATE_SUB(NOW(), INTERVAL 3 DAY), 1, 0, DATE_SUB(NOW(), INTERVAL 3 DAY), NOW()),
(8,  'RO20261224001', 7, 101, 2, 14, 11,   DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY) + INTERVAL 75 MINUTE, 75, 5.50, 1.50, 4.00, 0.00, 0.00, @rule_json, DATE_SUB(NOW(), INTERVAL 4 DAY), 1, 0, DATE_SUB(NOW(), INTERVAL 4 DAY), NOW()),
(9,  'RO20261224002', 4, 26,  1, 4,  3,    DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY) + INTERVAL 40 MINUTE, 40, 2.50, 1.50, 1.00, 0.00, 0.00, @rule_json, DATE_SUB(NOW(), INTERVAL 4 DAY), 1, 0, DATE_SUB(NOW(), INTERVAL 4 DAY), NOW()),
(10, 'RO20261223001', 5, 72,  2, 9,  NULL, DATE_SUB(NOW(), INTERVAL 5 DAY), NULL, NULL, 0.00, 0.00, 0.00, 0.00, 0.00, NULL, NULL, 2, 0, DATE_SUB(NOW(), INTERVAL 5 DAY), NOW());

-- ------------------------------------------------------------
-- 报修工单（status: 0待处理 1处理中 2已修复 3无法修复）
-- ------------------------------------------------------------
INSERT INTO repair_order
(id, bike_id, reporter_id, fault_type, description, images, status, handler_id, handle_result,
 priority_level, deadline_at, auto_assigned, rating_score, rating_comment,
 create_time, update_time, finish_time)
VALUES
(1, 18,  4, 1, '刹车失灵，无法正常制动，存在安全隐患', NULL, 0, NULL, NULL,
 2, DATE_ADD(NOW(), INTERVAL 4 HOUR), 0, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NULL),
(2, 3,   5, 2, '后轮胎漏气，骑行时明显颠簸', NULL, 1, 2, NULL,
 1, DATE_ADD(NOW(), INTERVAL 24 HOUR), 1, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 5 HOUR), NOW(), NULL),
(3, 40,  6, 4, '扫码后提示电量不足，无法开锁', NULL, 2, 3, '已更换电池并完成通电测试',
 1, DATE_ADD(NOW(), INTERVAL 1 DAY), 1, 5, '响应很快，处理到位',
 DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(4, 150, 7, 3, '链条松动，踩踏时有异响', NULL, 2, 2, '已紧固链条并加注润滑油',
 1, DATE_ADD(NOW(), INTERVAL 1 DAY), 1, 4, '处理及时',
 DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY));

-- ------------------------------------------------------------
-- 调度任务（status: 0待调度 1进行中 2已完成 3已取消）
-- ------------------------------------------------------------
INSERT INTO dispatch_task
(id, from_station_id, to_station_id, bike_count, status, operator_id, remark, source, create_time, update_time, finish_time)
VALUES
(1, 3,  1,  8,  2, 2, '早高峰前向图书馆补车', 'GREEDY', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 1,  4,  10, 2, 3, '教学区余量回补生活区', 'GREEDY', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, 12, 11, 6,  1, 2, '东宿舍区向图书馆调拨', 'MANUAL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NULL),
(4, 2,  6,  5,  0, NULL, '教学区余量向校门调拨', 'GREEDY', DATE_SUB(NOW(), INTERVAL 30 MINUTE), NOW(), NULL),
(5, 9,  3,  4,  0, NULL, '晚高峰教学区回流', 'TIDAL', NOW(), NOW(), NULL);

-- ------------------------------------------------------------
-- 钱包流水（type: RECHARGE充值 PAY消费 REFUND退款 FINE违停）
-- ------------------------------------------------------------
INSERT INTO wallet_transaction (user_id, type, amount, balance_after, biz_no, order_id, remark, create_time) VALUES
(4, 'RECHARGE',  50.00, 50.00, 'W20261228001', NULL,  '在线充值',            DATE_SUB(NOW(), INTERVAL 6 DAY)),
(4, 'PAY',       -2.50, 47.50, 'W20261227001', 2,     '骑行消费',            DATE_SUB(NOW(), INTERVAL 1 DAY)),
(4, 'PAY',       -2.50, 45.00, 'W20261224001', 9,     '骑行消费',            DATE_SUB(NOW(), INTERVAL 4 DAY)),
(5, 'RECHARGE',  30.00, 30.00, 'W20261228002', NULL,  '在线充值',            DATE_SUB(NOW(), INTERVAL 6 DAY)),
(5, 'PAY',       -1.50, 28.50, 'W20261227002', 3,     '骑行消费',            DATE_SUB(NOW(), INTERVAL 1 DAY)),
(5, 'PAY',       -3.50, 25.00, 'W20261226001', 4,     '骑行消费',            DATE_SUB(NOW(), INTERVAL 2 DAY)),
(5, 'REFUND',     1.00, 26.00, 'W20261226002', 3,     '申诉退款',            DATE_SUB(NOW(), INTERVAL 2 DAY)),
(6, 'RECHARGE',  20.00, 20.00, 'W20261228003', NULL,  '在线充值',            DATE_SUB(NOW(), INTERVAL 5 DAY)),
(6, 'PAY',       -1.50, 18.50, 'W20261226003', 5,     '骑行消费',            DATE_SUB(NOW(), INTERVAL 2 DAY)),
(7, 'RECHARGE',  80.00, 80.00, 'W20261228004', NULL,  '在线充值',            DATE_SUB(NOW(), INTERVAL 7 DAY)),
(7, 'PAY',       -6.50, 73.50, 'W20261225001', 7,     '骑行消费（含调度费）', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(7, 'PAY',       -5.50, 68.00, 'W20261224002', 8,     '骑行消费',            DATE_SUB(NOW(), INTERVAL 4 DAY));

-- ------------------------------------------------------------
-- 订单申诉（status: 0待处理 1已通过 2已驳回）
-- ------------------------------------------------------------
INSERT INTO order_appeal (order_id, user_id, reason_type, reason, status, refund_amount, handle_result, handler_id, create_time, update_time) VALUES
(3, 5, 1, '订单计费时长与实际骑行时长不符，申请复核', 1, 1.00, '核对轨迹后确认多计 1 元，已退款', 1, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(5, 6, 3, '还车时定位漂移被判定越界，申请免收调度费', 2, 0.00, '围栏判定正常，申诉不成立', 1, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ------------------------------------------------------------
-- 潮汐调度预案（status: 0待执行 1已执行 2已取消）
-- ------------------------------------------------------------
INSERT INTO tidal_plan (plan_name, time_window, from_station_id, to_station_id, bike_count, status, create_time, update_time) VALUES
('早高峰 生活区→教学区', '07:30-08:30', 4, 1,  12, 0, NOW(), NOW()),
('晚高峰 教学区→生活区', '17:30-18:30', 9, 3, 10, 0, NOW(), NOW());
