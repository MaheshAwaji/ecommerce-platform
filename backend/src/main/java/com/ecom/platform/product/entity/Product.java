package com.ecom.platform.product.entity;

import com.ecom.platform.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price; // DECIMAL, never double/float - see Phase 2 rationale

    @Column(name = "stock_qty", nullable = false)
    private Integer stockQty;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ProductImage> images = new ArrayList<>();

    /**
     * WHY @Version: enables Hibernate's optimistic locking. On UPDATE, Hibernate
     * generates: UPDATE products SET ..., version = version + 1 WHERE id = ? AND version = ?
     * If another transaction already incremented the version (e.g. concurrent checkout
     * decremented stock), this UPDATE affects 0 rows and Hibernate throws
     * OptimisticLockException - which the service layer catches and translates into
     * a "please retry, stock changed" response instead of silently overselling.
     */
    @Version
    @Column(nullable = false)
    private Long version;

    // Convenience method to keep both sides of the bidirectional relationship in sync
    public void addImage(ProductImage image) {
        images.add(image);
        image.setProduct(this);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Product other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
