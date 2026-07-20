package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FriendRequestCreateRequest {
    @NotNull
    private Long targetUserId;

    @Size(max = 255)
    private String message;
}
