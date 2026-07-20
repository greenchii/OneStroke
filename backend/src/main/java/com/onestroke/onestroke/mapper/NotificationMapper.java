package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.Notification;
import com.onestroke.onestroke.vo.NotificationVo;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface NotificationMapper {
    int insert(Notification notification);
    NotificationVo findById(@Param("id") Long id, @Param("userId") Long userId);
    List<NotificationVo> list(@Param("userId") Long userId, @Param("type") String type,
                              @Param("offset") int offset, @Param("limit") int limit);
    long count(@Param("userId") Long userId, @Param("type") String type);
    long countUnread(@Param("userId") Long userId);
    boolean existsForUser(@Param("id") Long id, @Param("userId") Long userId);
    int markRead(@Param("id") Long id, @Param("userId") Long userId);
    int markAllRead(@Param("userId") Long userId);
}
