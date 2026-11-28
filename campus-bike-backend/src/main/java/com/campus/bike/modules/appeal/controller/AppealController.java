package com.campus.bike.modules.appeal.controller;

import com.campus.bike.common.R;
import com.campus.bike.common.constant.Constants;
import com.campus.bike.modules.appeal.dto.AppealRequest;
import com.campus.bike.modules.appeal.dto.HandleAppealRequest;
import com.campus.bike.modules.appeal.entity.OrderAppeal;
import com.campus.bike.modules.appeal.service.AppealService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/appeals")
public class AppealController {

    @Autowired
    private AppealService appealService;

    @PostMapping("/order/{orderId}")
    public R<Long> create(@PathVariable Long orderId,
                          @Valid @RequestBody AppealRequest request,
                          HttpServletRequest httpRequest) {
        Long userId = (Long) httpRequest.getAttribute(Constants.ATTR_USER_ID);
        return R.ok(appealService.create(orderId, userId, request.getReason()));
    }

    @GetMapping("/mine")
    public R<List<OrderAppeal>> mine(HttpServletRequest httpRequest) {
        Long userId = (Long) httpRequest.getAttribute(Constants.ATTR_USER_ID);
        return R.ok(appealService.listByUser(userId));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<com.baomidou.mybatisplus.core.metadata.IPage<OrderAppeal>> page(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "20") long pageSize,
            @RequestParam(required = false) Integer status) {
        return R.ok(appealService.page(pageNum, pageSize, status));
    }

    @PutMapping("/{id}/handle")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public R<Void> handle(@PathVariable Long id,
                          @Valid @RequestBody HandleAppealRequest request,
                          HttpServletRequest httpRequest) {
        Long handlerId = (Long) httpRequest.getAttribute(Constants.ATTR_USER_ID);
        boolean approve = Boolean.TRUE.equals(request.getApprove());
        appealService.handle(id, handlerId, approve, request.getHandleResult());
        return R.ok();
    }
}
