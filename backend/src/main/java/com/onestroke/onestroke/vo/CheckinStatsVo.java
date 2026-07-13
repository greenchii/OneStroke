package com.onestroke.onestroke.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CheckinStatsVo {
    private Integer continuousDays;
    private Integer totalDays;
}
