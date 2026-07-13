package com.onestroke.onestroke.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class OverviewVo {
    private Integer checkinDays;
    private Integer studyHours;
    private Integer level;
    private Integer finished;
    private Integer exp;
    private Integer nextExp;
}
