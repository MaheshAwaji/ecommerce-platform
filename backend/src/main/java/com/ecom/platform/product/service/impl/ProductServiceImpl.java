package com.ecom.platform.product.service.impl;

import com.ecom.platform.common.aop.Auditable;
import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.product.dto.ProductMapper;
import com.ecom.platform.product.dto.ProductRequest;
import com.ecom.platform.product.dto.ProductResponse;
import com.ecom.platform.product.entity.Category;
import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.entity.ProductImage;
import com.ecom.platform.product.repository.CategoryRepository;
import com.ecom.platform.product.repository.ProductRepository;
import com.ecom.platform.product.repository.ProductSpecification;
import com.ecom.platform.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * WHY @RequiredArgsConstructor (Lombok) over @Autowired fields: 1. Constructor
 * injection makes dependencies explicit and IMMUTABLE (final fields) - the
 * class literally cannot be constructed in an invalid state. 2. Testable
 * without Spring context - just `new ProductServiceImpl(mockRepo, mockMapper,
 * ...)` in a plain JUnit test, no @MockBean / ApplicationContext needed. 3.
 * Field injection hides circular dependencies until runtime; constructor
 * injection fails fast at compile/startup time. This is Spring's own officially
 * recommended approach since Spring 4.3.
 */
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

	private final ProductRepository productRepository;
	private final CategoryRepository categoryRepository;
	private final ProductMapper productMapper;

	@Override
	@Transactional
	public ProductResponse createProduct(ProductRequest request) {
		Category category = categoryRepository.findById(request.categoryId())
				.orElseThrow(() -> new ResourceNotFoundException("Category", request.categoryId()));

		Product product = Product.builder().name(request.name()).description(request.description())
				.price(request.price()).stockQty(request.stockQty()).category(category).build();

		if (request.imageUrls() != null) {
			request.imageUrls().forEach(url -> product.addImage(ProductImage.builder().url(url).build()));
		}

		Product saved = productRepository.save(product);
		return productMapper.toResponse(saved);
	}

	@Override
	@Transactional(readOnly = true)
	@Cacheable(value = "products", key = "#id")
	public ProductResponse getProductById(Long id) {
		Product product = productRepository.findWithDetailsById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Product", id));
		return productMapper.toResponse(product);
	}

	@Override
	@Transactional(readOnly = true)
	public Page<ProductResponse> searchProducts(String keyword, Long categoryId, BigDecimal minPrice,
			BigDecimal maxPrice, Pageable pageable) {
		// Compose specifications - null predicates are automatically skipped
		Specification<Product> spec = Specification.where(ProductSpecification.nameContains(keyword))
				.and(ProductSpecification.hasCategory(categoryId))
				.and(ProductSpecification.priceBetween(minPrice, maxPrice));

		return productRepository.findAll(spec, pageable).map(productMapper::toResponse);
	}

	@Override
	@Transactional
	@CacheEvict(value = "products", key = "#id")
	public ProductResponse updateProduct(Long id, ProductRequest request) {
		Product product = productRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Product", id));

		Category category = categoryRepository.findById(request.categoryId())
				.orElseThrow(() -> new ResourceNotFoundException("Category", request.categoryId()));

		product.setName(request.name());
		product.setDescription(request.description());
		product.setPrice(request.price());
		product.setStockQty(request.stockQty());
		product.setCategory(category);
		// NOTE: no explicit save() call needed here - the entity is
		// "managed" (attached to the persistence context) inside this
		// @Transactional method, so Hibernate auto-flushes changes on
		// commit via dirty checking. This is standard JPA behavior,
		// and a very common interview question ("why didn't you call save()?").

		return productMapper.toResponse(product);
	}

	@Override
	@Transactional
	@Auditable(action = "PRODUCT_DELETED")
	@CacheEvict(value = "products", key = "#id")
	public void deleteProduct(Long id) {
		if (!productRepository.existsById(id)) {
			throw new ResourceNotFoundException("Product", id);
		}
		productRepository.deleteById(id);
	}

	/**
	 * WHY this method exists separately from updateProduct: Stock decrement is a
	 * highly concurrent, business-critical operation (called during checkout -
	 * Phase 6 order flow) protected by the
	 * 
	 * @Version optimistic lock on Product. If two customers buy the last unit
	 *          simultaneously, one transaction's UPDATE will affect 0 rows and
	 *          Hibernate throws OptimisticLockException (mapped to 409 in
	 *          GlobalExceptionHandler) - the losing request must retry or fail
	 *          gracefully, never silently oversell.
	 */
	@Override
	@Transactional
	@CacheEvict(value = "products", key = "#productId")
	public void decreaseStock(Long productId, int quantity) {
		Product product = productRepository.findById(productId)
				.orElseThrow(() -> new ResourceNotFoundException("Product", productId));

		if (product.getStockQty() < quantity) {
			throw new BusinessRuleException("INSUFFICIENT_STOCK", "Not enough stock for product: " + product.getName());
		}

		product.setStockQty(product.getStockQty() - quantity);
		// Dirty checking + @Version handles the rest on commit
	}
}