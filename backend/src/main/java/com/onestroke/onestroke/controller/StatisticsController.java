package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.StatisticsService;
import com.onestroke.onestroke.vo.OverviewVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    @GetMapping("/overview")
    public ApiResponse<OverviewVo> overview() {
        return ApiResponse.ok(statisticsService.overview(SecurityUtils.currentUserId()));
    }
}
