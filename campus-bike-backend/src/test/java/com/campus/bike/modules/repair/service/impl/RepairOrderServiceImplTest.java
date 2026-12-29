package com.campus.bike.modules.repair.service.impl;

import com.campus.bike.common.constant.Constants;
import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.repair.entity.RepairOrder;
import com.campus.bike.modules.repair.mapper.RepairOrderMapper;
import com.campus.bike.modules.user.mapper.UserMapper;
import com.campus.bike.modules.vehicle.entity.Bike;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报修工单规则单元测试：使用中车辆禁止报修、办结前必须先受理，不依赖数据库。
 */
@ExtendWith(MockitoExtension.class)
class RepairOrderServiceImplTest {

    @InjectMocks
    private RepairOrderServiceImpl service;

    @Mock
    private RepairOrderMapper repairOrderMapper;
    @Mock
    private BikeMapper bikeMapper;
    @Mock
    private UserMapper userMapper;

    @Test
    void createRepairOnInUseBikeIsRejected() {
        Bike bike = new Bike();
        bike.setId(7L);
        bike.setStatus(Constants.BIKE_STATUS_IN_USE);
        when(bikeMapper.selectById(7L)).thenReturn(bike);

        assertThatThrownBy(() -> service.create(100L, 7L, 1, "刹车失灵", null, null, null))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("骑行中");

        verify(bikeMapper, never()).updateById(any());
    }

    @Test
    void finishPendingRepairWithoutAssignIsRejected() {
        RepairOrder order = new RepairOrder();
        order.setId(1L);
        order.setStatus(RepairOrder.STATUS_PENDING);
        when(repairOrderMapper.selectById(1L)).thenReturn(order);

        assertThatThrownBy(() -> service.finish(1L, 2L, "done", true))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("先受理");

        verify(bikeMapper, never()).updateById(any());
    }
}
