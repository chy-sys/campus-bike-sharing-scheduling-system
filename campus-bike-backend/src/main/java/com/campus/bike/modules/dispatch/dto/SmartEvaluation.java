package com.campus.bike.modules.dispatch.dto;

import lombok.Data;

@Data
public class SmartEvaluation {
    private int totalTasks;
    private int finishedTasks;
    private double avgBikesMoved;
    private double imbalanceBefore;
    private double imbalanceAfter;
    private double improvementPercent;
    private String remark;
}
