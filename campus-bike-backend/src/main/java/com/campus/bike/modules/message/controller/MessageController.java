package com.campus.bike.modules.message.controller;

import com.campus.bike.common.R;
import com.campus.bike.modules.message.dto.MessageView;
import com.campus.bike.modules.message.service.MessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 运维端消息接口：聚合任务、工单、系统通知
 */
@RestController
@RequestMapping("/api/messages")
@PreAuthorize("hasAnyRole('STAFF','ADMIN')")
public class MessageController {

    @Autowired
    private MessageService messageService;

    @GetMapping
    public R<List<MessageView>> list(@RequestParam(defaultValue = "30") int limit) {
        return R.ok(messageService.list(limit));
    }
}
