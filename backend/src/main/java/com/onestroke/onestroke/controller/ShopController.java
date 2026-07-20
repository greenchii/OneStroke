package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.CartItemRequest;
import com.onestroke.onestroke.dto.CartQuantityRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.ShopService;
import com.onestroke.onestroke.vo.ShopBannerVo;
import com.onestroke.onestroke.vo.ShopCartVo;
import com.onestroke.onestroke.vo.ShopCategoryVo;
import com.onestroke.onestroke.vo.ShopProductVo;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/shop")
public class ShopController {

    private final ShopService shopService;

    @GetMapping("/categories")
    public ApiResponse<List<ShopCategoryVo>> listCategories() {
        return ApiResponse.ok(shopService.listCategories());
    }

    @GetMapping("/banner")
    public ApiResponse<ShopBannerVo> getBanner() {
        return ApiResponse.ok(shopService.getBanner());
    }

    @GetMapping("/products")
    public ApiResponse<List<ShopProductVo>> listProducts(
            @RequestParam(required = false, defaultValue = "all") String category,
            @RequestParam(required = false) Boolean featured) {
        return ApiResponse.ok(shopService.listProducts(category, featured));
    }

    @GetMapping("/cart")
    public ApiResponse<ShopCartVo> getCart() {
        return ApiResponse.ok(shopService.getCart(SecurityUtils.currentUserId()));
    }

    @PostMapping("/cart/items")
    public ApiResponse<ShopCartVo> addCartItem(@Valid @RequestBody CartItemRequest request) {
        return ApiResponse.ok(shopService.addCartItem(SecurityUtils.currentUserId(), request));
    }

    @PutMapping("/cart/items/{productId}")
    public ApiResponse<ShopCartVo> updateCartItem(
            @PathVariable Long productId,
            @Valid @RequestBody CartQuantityRequest request) {
        return ApiResponse.ok(shopService.updateCartItem(SecurityUtils.currentUserId(), productId, request));
    }

    @DeleteMapping("/cart/items/{productId}")
    public ApiResponse<ShopCartVo> removeCartItem(@PathVariable Long productId) {
        return ApiResponse.ok(shopService.removeCartItem(SecurityUtils.currentUserId(), productId));
    }
}
