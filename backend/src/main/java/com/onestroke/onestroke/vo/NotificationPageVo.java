package com.onestroke.onestroke.vo;

import java.util.List;
import java.util.Map;

public record NotificationPageVo(
        long unreadCount,
        Map<String, Long> categoryCounts,
        long total,
        List<NotificationVo> items) {
}
