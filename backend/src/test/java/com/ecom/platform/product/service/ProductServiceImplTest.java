package com.ecom.platform.product.service;

import com.ecom.platform.common.exception.BusinessRuleException;
import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.product.dto.ProductMapper;
import com.ecom.platform.product.dto.ProductRequest;
import com.ecom.platform.product.dto.ProductResponse;
import com.ecom.platform.product.entity.Category;
import com.ecom.platform.product.entity.Product;
import com.ecom.platform.product.repository.CategoryRepository;
import com.ecom.platform.product.repository.ProductRepository;
import com.ecom.platform.product.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * WHY @ExtendWith(MockitoExtension.class) instead of @SpringBootTest here:
 * this test needs ZERO Spring context, ZERO database, ZERO web server -
 * it's testing pure Java business logic in ProductServiceImpl with fake
 * (mocked) collaborators. @SpringBootTest would boot the ENTIRE
 * application (all beans, JPA, security filters, etc.) just to test one
 * method - taking seconds instead of milliseconds, for zero added
 * correctness. This is the "unit" in unit testing: isolate ONE class,
 * fake everything it depends on.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProductServiceImpl unit tests")
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductMapper productMapper;

    // WHY @InjectMocks: Mockito constructs a REAL ProductServiceImpl
    // instance and automatically wires the @Mock fields above into its
    // constructor - this is exactly how @RequiredArgsConstructor +
    // constructor injection makes testing easy WITHOUT Spring: no
    // ApplicationContext needed, just plain Java object construction.
    @InjectMocks
    private ProductServiceImpl productService;

    private Category category;
    private Product product;

    @BeforeEach
    void setUp() {
        category = Category.builder().id(1L).name("Electronics").build();
        product = Product.builder()
                .id(10L)
                .name("Laptop")
                .price(BigDecimal.valueOf(999.99))
                .stockQty(5)
                .category(category)
                .build();
    }

    @Nested
    @DisplayName("getProductById")
    class GetProductById {

        @Test
        @DisplayName("returns mapped response when product exists")
        void returnsProduct_whenFound() {
            // GIVEN
            when(productRepository.findWithDetailsById(10L)).thenReturn(Optional.of(product));
            ProductResponse expectedResponse = new ProductResponse(
                    10L, "Laptop", null, BigDecimal.valueOf(999.99), 5, "Electronics", 1L, List.of(), null);
            when(productMapper.toResponse(product)).thenReturn(expectedResponse);

            // WHEN
            ProductResponse result = productService.getProductById(10L);

            // THEN
            assertThat(result).isEqualTo(expectedResponse);
            // WHY verify() here in addition to asserting the return value:
            // confirms the SPECIFIC repository method with the SPECIFIC
            // id was called - catches a bug where, say, findById() was
            // called instead of findWithDetailsById() (which would
            // silently reintroduce the N+1 problem from Phase 2/3) even
            // though the test might still pass on the return value alone
            // if the mock were set up loosely.
            verify(productRepository).findWithDetailsById(10L);
        }

        @Test
        @DisplayName("throws ResourceNotFoundException when product does not exist")
        void throwsNotFound_whenMissing() {
            when(productRepository.findWithDetailsById(999L)).thenReturn(Optional.empty());

            // WHY assertThatThrownBy (AssertJ) over a plain try/catch or
            // @Test(expected=...): reads as a clear, fluent assertion of
            // BOTH the exception type AND (optionally) its message in one
            // chain, and fails with a clear message if NO exception was
            // thrown at all - a try/catch with no assertion in the catch
            // block can silently pass even if nothing was ever thrown.
            assertThatThrownBy(() -> productService.getProductById(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("999");
        }
    }

    @Nested
    @DisplayName("decreaseStock")
    class DecreaseStock {

        @Test
        @DisplayName("decrements stock when sufficient quantity available")
        void decrementsStock_whenSufficient() {
            when(productRepository.findById(10L)).thenReturn(Optional.of(product));

            productService.decreaseStock(10L, 3);

            // WHY assert on the ENTITY's field directly, not a return
            // value: decreaseStock() returns void - its real effect is
            // MUTATING the managed entity (relying on Hibernate dirty
            // checking, per the Phase 3 design) - the test must verify
            // that mutation happened on the object itself.
            assertThat(product.getStockQty()).isEqualTo(2);
        }

        @Test
        @DisplayName("throws BusinessRuleException when stock is insufficient")
        void throwsBusinessRuleException_whenInsufficientStock() {
            when(productRepository.findById(10L)).thenReturn(Optional.of(product));

            assertThatThrownBy(() -> productService.decreaseStock(10L, 999))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("Laptop");

            // WHY assert stock is UNCHANGED after the failed attempt:
            // proves the method fails BEFORE mutating state, not after -
            // a subtle but important correctness property. A buggy
            // implementation might decrement first and check second,
            // corrupting data even on the failure path.
            assertThat(product.getStockQty()).isEqualTo(5);
        }
    }

    @Nested
    @DisplayName("createProduct")
    class CreateProduct {

        @Test
        @DisplayName("throws ResourceNotFoundException when category does not exist")
        void throwsNotFound_whenCategoryMissing() {
            ProductRequest request = new ProductRequest(
                    "New Product", "desc", BigDecimal.TEN, 10, 999L, List.of());
            when(categoryRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> productService.createProduct(request))
                    .isInstanceOf(ResourceNotFoundException.class);

            // WHY verify save() was NEVER called: confirms the method
            // fails FAST on invalid input, before attempting any
            // persistence - a common bug is validating AFTER already
            // starting to build/save the entity.
            verify(productRepository, never()).save(any());
        }
    }
}