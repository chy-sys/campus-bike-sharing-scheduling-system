package com.campus.bike.modules.message.service;

import com.campus.bike.modules.message.dto.MessageView;

import java.util.List;

/**
 * 运维端消息：聚合调度任务、报修工单、系统通知，按时间倒序返回
 */
public interface MessageService {

    /**
     * 最近消息列表
     *
     * @param limit 返回条数上限
     * @return 消息列表
     */
    List<MessageView> list(int limit);
}
