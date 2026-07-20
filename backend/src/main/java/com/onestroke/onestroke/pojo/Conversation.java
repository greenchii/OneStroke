package com.onestroke.onestroke.pojo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Conversation {
    private Long id;
    private String type;
    private String directPairKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
