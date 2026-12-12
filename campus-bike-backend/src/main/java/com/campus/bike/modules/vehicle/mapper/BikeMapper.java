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
}
