package com.onestroke.onestroke.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CheckinVo {
    private Boolean checked;
    private Integer days;
}
