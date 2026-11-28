-- 广西大学校园共享单车参考站点（GCJ-02 坐标）
-- 说明：站点名称、区域、经纬度由用户提供；在站车辆数为平峰模拟值，不代表真实运营数据。
-- 执行后在管理后台“站点管理”和“数据看板”地图中展示 16 个站点。

USE bike_db;

INSERT INTO station (id, name, area, longitude, latitude, capacity, current_count, status) VALUES
(1,  '西校园图书馆站',   '教学中心区', 108.2913000, 22.8437000, 30, 22, 1),
(2,  '综合楼教学站',     '西教学区',   108.2936000, 22.8452000, 25, 18, 1),
(3,  '西苑食堂站',       '西生活区',   108.2898000, 22.8428000, 20, 11, 1),
(4,  '西宿舍 1-6 栋站',  '西生活区',   108.2886000, 22.8413000, 30, 14, 1),
(5,  '西宿舍 7-12 栋站', '西生活区',   108.2873000, 22.8439000, 25, 12, 1),
(6,  '南门出入口站',     '校门枢纽',   108.2902000, 22.8396000, 20,  9, 1),
(7,  '东门出入口站',     '校门枢纽',   108.2969000, 22.8433000, 15,  7, 1),
(8,  '西体育馆站',       '文体区',     108.2943000, 22.8409000, 15,  5, 1),
(9,  '化工学院站',       '西教学区',   108.2956000, 22.8466000, 20, 15, 1),
(10, '机械学院站',       '西教学区',   108.2922000, 22.8479000, 20, 13, 1),
(11, '东校园图书馆站',   '东教学区',   108.2999000, 22.8457000, 20, 16, 1),
(12, '东宿舍区站',       '东生活区',   108.3022000, 22.8443000, 30, 13, 1),
(13, '东苑食堂站',       '东生活区',   108.3006000, 22.8436000, 15,  8, 1),
(14, '农学院站',         '东教学区',   108.3013000, 22.8473000, 20, 14, 1),
(15, '北门出入口站',     '校门枢纽',   108.2988000, 22.8496000, 15,  6, 1),
(16, '校医院站',         '配套服务区', 108.2976000, 22.8416000, 10,  4, 1)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    area = VALUES(area),
    longitude = VALUES(longitude),
    latitude = VALUES(latitude),
    capacity = VALUES(capacity),
    current_count = VALUES(current_count),
    status = VALUES(status);

-- 按各站点在站车辆数生成 187 辆平峰模拟车辆，保证 bike 表与 station.current_count 一致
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
WHERE n <= 187
ON DUPLICATE KEY UPDATE
    bikenumber = VALUES(bikenumber),
    station_id = VALUES(station_id),
    battery = VALUES(battery),
    status = VALUES(status);

-- 车辆坐标在所属站点附近做微小偏移，避免全部重合
UPDATE bike b
JOIN station s ON b.station_id = s.id
SET b.longitude = ROUND(s.longitude + (((b.id % 5) - 2) * 0.00005), 6),
    b.latitude  = ROUND(s.latitude  + (((b.id % 3) - 1) * 0.00005), 6);
