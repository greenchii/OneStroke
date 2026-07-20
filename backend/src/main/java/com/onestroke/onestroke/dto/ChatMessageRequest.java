package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChatMessageRequest {
    @Size(max = 64)
    private String clientMessageId;

    @NotBlank
    @Pattern(regexp = "text|image")
    private String type;

    @Size(max = 2000)
    private String content;

    @Size(max = 1024)
    private String image;
}
