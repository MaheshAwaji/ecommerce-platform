package com.ecom.platform.product.service.impl;

import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.product.dto.CategoryRequest;
import com.ecom.platform.product.dto.CategoryResponse;
import com.ecom.platform.product.entity.Category;
import com.ecom.platform.product.repository.CategoryRepository;
import com.ecom.platform.product.repository.ProductRepository;
import com.ecom.platform.product.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

	private final CategoryRepository categoryRepository;
	private final ProductRepository productRepository;

	@Override
	@Transactional
	@CacheEvict(value = "categoryTree", allEntries = true)
	public CategoryResponse createCategory(CategoryRequest request) {
		Category parent = null;
		if (request.parentId() != null) {
			parent = categoryRepository.findById(request.parentId())
					.orElseThrow(() -> new ResourceNotFoundException("Category", request.parentId()));
		}

		Category category = Category.builder().name(request.name()).parent(parent).build();

		return toResponse(categoryRepository.save(category));
	}

	@Override
	@Transactional(readOnly = true)
	public CategoryResponse getCategoryById(Long id) {
		Category category = categoryRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Category", id));
		return toResponse(category);
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryResponse> getSubcategories(Long parentId) {
		// Validate the parent exists first - fail fast with a clear 404
		// instead of silently returning an empty list for a bad ID.
		if (!categoryRepository.existsById(parentId)) {
			throw new ResourceNotFoundException("Category", parentId);
		}
		return categoryRepository.findByParentId(parentId).stream().map(this::toResponse).collect(Collectors.toList());
	}

	@Override
	@Transactional(readOnly = true)
	@Cacheable(value = "categoryTree")
	public List<CategoryResponse> getCategoryTree() {
		return categoryRepository.findByParentIsNull().stream().map(this::buildTree).collect(Collectors.toList());
	}

	/**
	 * WHY recursive (N+1 per level) is an accepted tradeoff here: category depth is
	 * typically shallow (2-3 levels: Electronics -> Mobiles -> Smartphones), so
	 * this stays cheap in practice. For deep or frequently-read trees, this is a
	 * strong caching candidate (Redis, Phase 6) rather than a query-optimization
	 * problem.
	 */
	private CategoryResponse buildTree(Category category) {
		List<CategoryResponse> children = categoryRepository.findByParentId(category.getId()).stream()
				.map(this::buildTree).collect(Collectors.toList());
		return new CategoryResponse(category.getId(), category.getName(),
				category.getParent() != null ? category.getParent().getId() : null, children);
	}

	@Override
	@Transactional
	@CacheEvict(value = "categoryTree", allEntries = true)
	public void deleteCategory(Long id) {
		Category category = categoryRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Category", id));

		if (!categoryRepository.findByParentId(id).isEmpty()) {
			throw new BusinessRuleException("CATEGORY_HAS_CHILDREN",
					"Cannot delete a category that has subcategories. Delete or reassign them first.");
		}
		// WHY existsByCategoryId (not findAll + filter): avoids loading the
		// entire products table into memory just to check membership -
		// this generates a single efficient EXISTS query.
		if (productRepository.existsByCategoryId(id)) {
			throw new BusinessRuleException("CATEGORY_HAS_PRODUCTS",
					"Cannot delete a category that still has products assigned to it.");
		}

		categoryRepository.delete(category);
	}

	private CategoryResponse toResponse(Category category) {
		return new CategoryResponse(category.getId(), category.getName(),
				category.getParent() != null ? category.getParent().getId() : null, null);
	}
}