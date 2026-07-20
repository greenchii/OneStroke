package com.onestroke.onestroke.pojo;

import lombok.Data;

@Data
public class ShopCartItem {
    private Long id;
    private Long userId;
    private Long productId;
    private Integer quantity;
    private ShopProduct product;
}
