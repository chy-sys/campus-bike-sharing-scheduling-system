package com.campus.bike.modules.appeal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.bike.modules.appeal.entity.OrderAppeal;

import java.util.List;

public interface AppealService {
    Long create(Long orderId, Long userId, String reason);

    IPage<OrderAppeal> page(long pageNum, long pageSize, Integer status);

    List<OrderAppeal> listByUser(Long userId);

    void handle(Long id, Long handlerId, boolean approve, String handleResult);
}
