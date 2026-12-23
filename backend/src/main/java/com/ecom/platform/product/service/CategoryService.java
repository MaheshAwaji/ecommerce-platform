package com.ecom.platform.product.service;

import com.ecom.platform.product.dto.CategoryRequest;
import com.ecom.platform.product.dto.CategoryResponse;

import java.util.List;

public interface CategoryService {

    CategoryResponse createCategory(CategoryRequest request);

    CategoryResponse getCategoryById(Long id);

    List<CategoryResponse> getSubcategories(Long parentId);

    List<CategoryResponse> getCategoryTree(); // full nested tree from roots down

    void deleteCategory(Long id);
}