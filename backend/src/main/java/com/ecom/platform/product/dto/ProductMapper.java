package com.ecom.platform.product.dto;

import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.entity.ProductImage;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStockQty(),
                product.getCategory() != null ? product.getCategory().getName() : null,
                product.getCategory() != null ? product.getCategory().getId() : null,
                mapImageUrls(product),
                product.getCreatedAt()
        );
    }

    private List<String> mapImageUrls(Product product) {
        return product.getImages().stream()
                .map(ProductImage::getUrl)
                .collect(Collectors.toList());
    }
}