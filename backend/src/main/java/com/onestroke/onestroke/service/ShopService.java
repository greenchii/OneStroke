package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.CartItemRequest;
import com.onestroke.onestroke.dto.CartQuantityRequest;
import com.onestroke.onestroke.vo.ShopBannerVo;
import com.onestroke.onestroke.vo.ShopCartVo;
import com.onestroke.onestroke.vo.ShopCategoryVo;
import com.onestroke.onestroke.vo.ShopProductVo;
import java.util.List;

public interface ShopService {
    List<ShopCategoryVo> listCategories();

    ShopBannerVo getBanner();

    List<ShopProductVo> listProducts(String category, Boolean featured);

    ShopCartVo getCart(Long userId);

    ShopCartVo addCartItem(Long userId, CartItemRequest request);

    ShopCartVo updateCartItem(Long userId, Long productId, CartQuantityRequest request);

    ShopCartVo removeCartItem(Long userId, Long productId);
}
