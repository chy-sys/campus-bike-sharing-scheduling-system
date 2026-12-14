package com.campus.bike.modules.appeal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.modules.appeal.dto.AppealRequest;
import com.campus.bike.modules.appeal.dto.HandleAppealRequest;
import com.campus.bike.modules.appeal.entity.OrderAppeal;

import java.util.List;

public interface AppealService {
    Long create(Long orderId, Long userId, AppealRequest request);

    IPage<OrderAppeal> page(long pageNum, long pageSize, Integer status);

    List<OrderAppeal> listByUser(Long userId);

    OrderAppeal getById(Long id);

    void handle(Long id, Long handlerId, HandleAppealRequest request);
}
