package com.campus.bike.modules.dispatch.service.impl;

import com.campus.bike.common.exception.BizException;
import com.campus.bike.modules.dispatch.entity.DispatchTask;
import com.campus.bike.modules.dispatch.mapper.DispatchTaskMapper;
import com.campus.bike.modules.station.entity.Station;
import com.campus.bike.modules.station.mapper.StationMapper;
import com.campus.bike.modules.station.service.StationService;
import com.campus.bike.modules.vehicle.mapper.BikeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 调度规则单元测试：任务状态约束、创建去重与车辆预占，不依赖数据库。
 */
@ExtendWith(MockitoExtension.class)
class DispatchServiceImplTest {

    @InjectMocks
    private DispatchServiceImpl service;

    @Mock
    private DispatchTaskMapper dispatchTaskMapper;
    @Mock
    private StationMapper stationMapper;
    @Mock
    private BikeMapper bikeMapper;
    @Mock
    private StationService stationService;

    private DispatchTask task(int status) {
        DispatchTask t = new DispatchTask();
        t.setId(1L);
        t.setFromStationId(2L);
        t.setToStationId(1L);
        t.setBikeCount(3);
        t.setStatus(status);
        return t;
    }

    private Station station(Long id, int count) {
        Station s = new Station();
        s.setId(id);
        s.setCurrentCount(count);
        s.setCapacity(50);
        return s;
    }

    @Test
    void finishPendingTaskIsRejected() {
        when(dispatchTaskMapper.selectById(1L)).thenReturn(task(DispatchTask.STATUS_PENDING));

        assertThatThrownBy(() -> service.finish(1L, 99L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("进行中");
    }

    @Test
    void finishFinishedTaskIsRejected() {
        when(dispatchTaskMapper.selectById(1L)).thenReturn(task(DispatchTask.STATUS_FINISHED));

        assertThatThrownBy(() -> service.finish(1L, 99L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已完成");
    }

    @Test
    void createTaskRejectsDuplicateForSameStationPair() {
        DispatchTask t = task(DispatchTask.STATUS_PENDING);
        t.setId(null);
        when(stationMapper.selectById(2L)).thenReturn(station(2L, 20));
        when(stationMapper.selectById(1L)).thenReturn(station(1L, 10));
        when(dispatchTaskMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.createTask(t))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("已存在未完成");
    }

    @Test
    void createTaskRejectsWhenReserveInsufficient() {
        DispatchTask t = task(DispatchTask.STATUS_PENDING);
        t.setId(null);
        when(stationMapper.selectById(2L)).thenReturn(station(2L, 20));
        when(stationMapper.selectById(1L)).thenReturn(station(1L, 10));
        when(dispatchTaskMapper.selectCount(any())).thenReturn(0L);
        when(bikeMapper.reserveForDispatch(any(), eq(2L), eq(3))).thenReturn(2);

        assertThatThrownBy(() -> service.createTask(t))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("无法预占");
    }
}
