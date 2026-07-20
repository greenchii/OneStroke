package com.onestroke.onestroke.pojo;

import lombok.Data;

@Data
public class ShopCategory {
    private Long id;
    private String categoryKey;
    private String label;
    private String icon;
    private Integer sortOrder;
}
