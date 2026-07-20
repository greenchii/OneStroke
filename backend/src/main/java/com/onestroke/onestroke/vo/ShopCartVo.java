package com.onestroke.onestroke.vo;

import java.util.List;
import lombok.Data;

@Data
public class ShopCartVo {
    private Integer totalQuantity;
    private Integer totalAmount;
    private List<ShopCartItemVo> items;
}
