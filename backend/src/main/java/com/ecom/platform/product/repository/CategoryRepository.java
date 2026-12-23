package com.ecom.platform.product.repository;

import com.ecom.platform.product.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    // WHY "IsNull": finds top-level categories (no parent) - the roots of the tree
    List<Category> findByParentIsNull();

    List<Category> findByParentId(Long parentId);
}