package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.ShopCartItem;
import com.onestroke.onestroke.pojo.ShopCategory;
import com.onestroke.onestroke.pojo.ShopProduct;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface ShopMapper {
    List<ShopCategory> findCategories();

    List<ShopProduct> findProducts(@Param("category") String category, @Param("featured") Boolean featured);

    ShopProduct findProductById(@Param("id") Long id);

    List<ShopCartItem> findCartItems(@Param("userId") Long userId);

    ShopCartItem findCartItem(@Param("userId") Long userId, @Param("productId") Long productId);

    int insertCartItem(@Param("userId") Long userId, @Param("productId") Long productId, @Param("quantity") Integer quantity);

    int updateCartItem(@Param("userId") Long userId, @Param("productId") Long productId, @Param("quantity") Integer quantity);

    int deleteCartItem(@Param("userId") Long userId, @Param("productId") Long productId);
}
