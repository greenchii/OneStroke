package com.onestroke.onestroke.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CartQuantityRequest {
    @NotNull
    @Min(0)
    private Integer quantity;
}
