package com.onestroke.onestroke.pojo;

import lombok.Data;

@Data
public class ShopProduct {
    private Long id;
    private String name;
    private String category;
    private Integer price;
    private String image;
    private Boolean featured;
    private String size;
    private Integer stock;
}
