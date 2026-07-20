package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.dto.CartItemRequest;
import com.onestroke.onestroke.dto.CartQuantityRequest;
import com.onestroke.onestroke.mapper.ShopMapper;
import com.onestroke.onestroke.pojo.ShopCartItem;
import com.onestroke.onestroke.pojo.ShopCategory;
import com.onestroke.onestroke.pojo.ShopProduct;
import com.onestroke.onestroke.service.ShopService;
import com.onestroke.onestroke.vo.ShopBannerVo;
import com.onestroke.onestroke.vo.ShopCartItemVo;
import com.onestroke.onestroke.vo.ShopCartVo;
import com.onestroke.onestroke.vo.ShopCategoryVo;
import com.onestroke.onestroke.vo.ShopProductVo;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShopServiceImpl implements ShopService {

    private final ShopMapper shopMapper;

    @Override
    @Transactional(readOnly = true)
    public List<ShopCategoryVo> listCategories() {
        return shopMapper.findCategories().stream().map(this::toCategoryVo).toList();
    }

    @Override
    public ShopBannerVo getBanner() {
        return new ShopBannerVo(
                "书法必备套装 限时8折",
                "精选正宗文房四宝，助力书法学习之路",
                "https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=1200&q=80");
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopProductVo> listProducts(String category, Boolean featured) {
        String filterCategory = "all".equals(category) ? null : category;
        return shopMapper.findProducts(filterCategory, featured).stream().map(this::toProductVo).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ShopCartVo getCart(Long userId) {
        return toCartVo(shopMapper.findCartItems(userId));
    }

    @Override
    @Transactional
    public ShopCartVo addCartItem(Long userId, CartItemRequest request) {
        ensureProduct(request.getProductId());
        int quantity = request.getQuantity() == null ? 1 : request.getQuantity();
        ShopCartItem existing = shopMapper.findCartItem(userId, request.getProductId());
        if (existing == null) {
            shopMapper.insertCartItem(userId, request.getProductId(), quantity);
        } else {
            shopMapper.updateCartItem(userId, request.getProductId(), existing.getQuantity() + quantity);
        }
        return getCart(userId);
    }

    @Override
    @Transactional
    public ShopCartVo updateCartItem(Long userId, Long productId, CartQuantityRequest request) {
        ensureProduct(productId);
        if (request.getQuantity() == 0) {
            shopMapper.deleteCartItem(userId, productId);
        } else if (shopMapper.findCartItem(userId, productId) == null) {
            shopMapper.insertCartItem(userId, productId, request.getQuantity());
        } else {
            shopMapper.updateCartItem(userId, productId, request.getQuantity());
        }
        return getCart(userId);
    }

    @Override
    @Transactional
    public ShopCartVo removeCartItem(Long userId, Long productId) {
        ensureProduct(productId);
        shopMapper.deleteCartItem(userId, productId);
        return getCart(userId);
    }

    private void ensureProduct(Long productId) {
        if (shopMapper.findProductById(productId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Product not found");
        }
    }

    private ShopCartVo toCartVo(List<ShopCartItem> items) {
        List<ShopCartItemVo> itemVos = items.stream().map(this::toCartItemVo).toList();
        ShopCartVo vo = new ShopCartVo();
        vo.setItems(itemVos);
        vo.setTotalQuantity(itemVos.stream().mapToInt(ShopCartItemVo::getQuantity).sum());
        vo.setTotalAmount(itemVos.stream()
                .mapToInt(item -> item.getQuantity() * item.getProduct().getPrice())
                .sum());
        return vo;
    }

    private ShopCartItemVo toCartItemVo(ShopCartItem item) {
        ShopCartItemVo vo = new ShopCartItemVo();
        vo.setProductId(item.getProductId());
        vo.setQuantity(item.getQuantity());
        vo.setProduct(toProductVo(item.getProduct()));
        return vo;
    }

    private ShopCategoryVo toCategoryVo(ShopCategory category) {
        ShopCategoryVo vo = new ShopCategoryVo();
        vo.setKey(category.getCategoryKey());
        vo.setLabel(category.getLabel());
        vo.setIcon(category.getIcon());
        return vo;
    }

    private ShopProductVo toProductVo(ShopProduct product) {
        ShopProductVo vo = new ShopProductVo();
        vo.setId(product.getId());
        vo.setName(product.getName());
        vo.setCategory(product.getCategory());
        vo.setPrice(product.getPrice());
        vo.setImage(product.getImage());
        vo.setFeatured(product.getFeatured());
        vo.setSize(product.getSize());
        vo.setStock(product.getStock());
        return vo;
    }
}
