package com.campus.bike.modules.vehicle.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bike.modules.vehicle.entity.Bike;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface BikeMapper extends BaseMapper<Bike> {

    /** 条件抢占车辆：只有可用状态才能置为骑行中，返回受影响行数 */
    @Update("UPDATE bike SET status = 2, update_time = NOW() WHERE id = #{id} AND status = 1")
    int tryLock(@Param("id") Long id);

    /** 调度预占：把调出站点中可用且未被预占的车辆标记为属于某任务，返回实际预占数量 */
    @Update("UPDATE bike SET reserved_task_id = #{taskId}, update_time = NOW() "
            + "WHERE station_id = #{stationId} AND status = 1 AND reserved_task_id IS NULL LIMIT #{count}")
    int reserveForDispatch(@Param("taskId") Long taskId, @Param("stationId") Long stationId, @Param("count") int count);

    /** 释放某任务预占的车辆 */
    @Update("UPDATE bike SET reserved_task_id = NULL, update_time = NOW() WHERE reserved_task_id = #{taskId}")
    int releaseReservation(@Param("taskId") Long taskId);
}
