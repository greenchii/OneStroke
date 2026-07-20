package com.onestroke.onestroke.service;

import com.onestroke.onestroke.vo.NotificationPageVo;
import com.onestroke.onestroke.vo.NotificationVo;

public interface NotificationService {
    NotificationPageVo list(Long userId, String type, int page, int size);
    int markRead(Long userId, Long id);
    int markAllRead(Long userId);
    NotificationVo create(Long userId, Long actorUserId, String type, String title,
                          String targetType, Long targetId);
}
