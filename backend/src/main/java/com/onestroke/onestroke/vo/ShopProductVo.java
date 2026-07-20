package com.onestroke.onestroke.vo;

import lombok.Data;

@Data
public class ShopProductVo {
    private Long id;
    private String name;
    private String category;
    private Integer price;
    private String image;
    private Boolean featured;
    private String size;
    private Integer stock;
}
