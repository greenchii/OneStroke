package com.onestroke.onestroke.realtime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.OffsetDateTime;
import java.util.UUID;

public record RealtimeEvent(
        @JsonIgnore UUID eventId,
        String type,
        Object payload,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime timestamp) {

    public static RealtimeEvent of(String type, Object payload) {
        return new RealtimeEvent(UUID.randomUUID(), type, payload, OffsetDateTime.now());
    }
}
