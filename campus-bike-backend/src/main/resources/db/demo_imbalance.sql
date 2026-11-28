-- 演示用供需失衡数据：图书馆站接近满载，体育馆站与校医院站缺车
-- 执行后调度建议 / 贪心自动建单会产生从图书馆站调往缺车站点的任务。

USE bike_db;

UPDATE bike
SET station_id = 1,
    longitude = 108.2913000,
    latitude = 22.8437000,
    update_time = NOW()
WHERE id IN (SELECT id FROM (SELECT id FROM bike WHERE station_id = 8 ORDER BY id LIMIT 4) a);

UPDATE bike
SET station_id = 1,
    longitude = 108.2913000,
    latitude = 22.8437000,
    update_time = NOW()
WHERE id IN (SELECT id FROM (SELECT id FROM bike WHERE station_id = 16 ORDER BY id LIMIT 2) b);

UPDATE bike b
JOIN station s ON b.station_id = s.id
SET b.longitude = ROUND(s.longitude + (((b.id % 5) - 2) * 0.00005), 6),
    b.latitude = ROUND(s.latitude + (((b.id % 3) - 1) * 0.00005), 6);

UPDATE station s
SET s.current_count = (SELECT COUNT(*) FROM bike b WHERE b.station_id = s.id),
    s.update_time = NOW();
