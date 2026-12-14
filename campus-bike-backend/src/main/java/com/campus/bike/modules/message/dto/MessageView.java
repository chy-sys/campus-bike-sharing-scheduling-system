package com.campus.bike.modules.message.dto;

import lombok.Data;

/**
 * 消息流条目：把派单、报修、系统通知统一成一条消息，供运维端消息页分类展示
 */
@Data
public class MessageView {

    /** 稳定标识：task-{id} / repair-{id} / system-1 */
    private String id;
    /** 类型：task 任务 / repair 工单 / system 系统 */
    private String type;
    /** 标题 */
    private String title;
    /** 摘要 */
    private String summary;
    /** 发生时间 yyyy-MM-dd HH:mm:ss */
    private String time;
    /** 关联业务ID，跳转任务/工单详情用 */
    private Long bizId;
}
