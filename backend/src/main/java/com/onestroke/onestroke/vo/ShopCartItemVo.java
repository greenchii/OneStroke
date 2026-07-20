package com.onestroke.onestroke.vo;

import lombok.Data;

@Data
public class ShopCartItemVo {
    private Long productId;
    private Integer quantity;
    private ShopProductVo product;
}
