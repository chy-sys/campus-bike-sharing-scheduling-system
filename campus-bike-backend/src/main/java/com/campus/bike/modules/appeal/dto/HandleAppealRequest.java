package com.campus.bike.modules.appeal.dto;

import lombok.Data;

@Data
public class HandleAppealRequest {
    private Boolean approve;
    private String handleResult;
}
