package com.onestroke.onestroke.realtime;

import java.time.OffsetDateTime;
import java.util.UUID;

public record RealtimeEvent(UUID eventId, String type, OffsetDateTime occurredAt, Object data) {

    public static RealtimeEvent of(String type, Object data) {
        return new RealtimeEvent(UUID.randomUUID(), type, OffsetDateTime.now(), data);
    }
}
