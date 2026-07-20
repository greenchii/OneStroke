package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.mapper.NotificationMapper;
import com.onestroke.onestroke.pojo.Notification;
import com.onestroke.onestroke.realtime.RealtimeEvent;
import com.onestroke.onestroke.realtime.RealtimeEventPublisher;
import com.onestroke.onestroke.service.NotificationService;
import com.onestroke.onestroke.vo.NotificationPageVo;
import com.onestroke.onestroke.vo.NotificationVo;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final List<String> CATEGORIES = List.of("all", "like", "comment", "follow", "system", "friend");
    private static final Set<String> CATEGORY_SET = Set.copyOf(CATEGORIES);

    private final NotificationMapper notificationMapper;
    private final RealtimeEventPublisher realtimeEventPublisher;

    @Override
    @Transactional(readOnly = true)
    public NotificationPageVo list(Long userId, String type, int page, int size) {
        if (!CATEGORY_SET.contains(type)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid notification type");
        }
        if (page < 1 || size < 1 || size > 100) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid pagination");
        }
        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        for (String category : CATEGORIES) {
            categoryCounts.put(category, notificationMapper.count(userId, category));
        }
        int offset = (page - 1) * size;
        return new NotificationPageVo(
                notificationMapper.countUnread(userId),
                categoryCounts,
                notificationMapper.count(userId, type),
                notificationMapper.list(userId, type, offset, size));
    }

    @Override
    @Transactional
    public int markRead(Long userId, Long id) {
        int updated = notificationMapper.markRead(id, userId);
        if (updated == 0 && !notificationMapper.existsForUser(id, userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Notification not found");
        }
        return updated;
    }

    @Override
    @Transactional
    public int markAllRead(Long userId) {
        return notificationMapper.markAllRead(userId);
    }

    @Override
    @Transactional
    public NotificationVo create(Long userId, Long actorUserId, String type, String title,
                                 String targetType, Long targetId) {
        if (!CATEGORY_SET.contains(type) || "all".equals(type)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid notification type");
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setActorUserId(actorUserId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setReadFlag(false);
        notification.setTargetType(targetType);
        notification.setTargetId(targetId);
        notificationMapper.insert(notification);
        NotificationVo created = notificationMapper.findById(notification.getId(), userId);
        realtimeEventPublisher.publishAfterCommit(List.of(userId), "notifications",
                RealtimeEvent.of("NOTIFICATION_CREATED", created));
        return created;
    }
}
