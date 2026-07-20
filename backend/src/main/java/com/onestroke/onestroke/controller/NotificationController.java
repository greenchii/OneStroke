package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.NotificationService;
import com.onestroke.onestroke.vo.NotificationPageVo;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/api/notifications")
    public ApiResponse<NotificationPageVo> list(
            @RequestParam(defaultValue = "all") String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(notificationService.list(SecurityUtils.currentUserId(), type, page, size));
    }

    @PutMapping("/api/notifications/{id}/read")
    public ApiResponse<Map<String, Integer>> markRead(@PathVariable Long id) {
        return ApiResponse.ok(Map.of("updated", notificationService.markRead(SecurityUtils.currentUserId(), id)));
    }

    @PutMapping("/api/notifications/read-all")
    public ApiResponse<Map<String, Integer>> markAllRead() {
        return ApiResponse.ok(Map.of("updated", notificationService.markAllRead(SecurityUtils.currentUserId())));
    }
}
