package com.onestroke.onestroke.realtime;

import java.util.Collection;

public interface RealtimeEventPublisher {

    void publishAfterCommit(Collection<Long> userIds, String queue, RealtimeEvent event);
}
