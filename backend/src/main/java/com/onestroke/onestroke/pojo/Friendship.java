package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Friendship {
    private Long userId;
    private Long friendUserId;
    private LocalDateTime createdAt;
}
