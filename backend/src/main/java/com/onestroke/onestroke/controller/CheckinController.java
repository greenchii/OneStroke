package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.CheckinRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.CheckinService;
import com.onestroke.onestroke.vo.CheckinStatsVo;
import com.onestroke.onestroke.vo.CheckinVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/checkin")
public class CheckinController {

    private final CheckinService checkinService;

    @GetMapping("/today")
    public ApiResponse<CheckinVo> today() {
        return ApiResponse.ok(checkinService.today(SecurityUtils.currentUserId()));
    }

    @PostMapping
    public ApiResponse<CheckinVo> checkin(@RequestBody(required = false) CheckinRequest request) {
        return ApiResponse.ok(checkinService.checkin(SecurityUtils.currentUserId(), request));
    }

    @GetMapping("/stats")
    public ApiResponse<CheckinStatsVo> stats() {
        return ApiResponse.ok(checkinService.stats(SecurityUtils.currentUserId()));
    }
}
