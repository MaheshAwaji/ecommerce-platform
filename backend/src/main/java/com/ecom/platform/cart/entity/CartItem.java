package com.ecom.platform.cart.entity;

import com.ecom.platform.product.entity.Product;
import com.ecom.platform.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

/**
 * TEMPORARY DESIGN NOTE: this table exists because Redis isn't configured
 * until Phase 6. A cart is naturally ephemeral, high-write, low-durability
 * data - a textbook Redis use case (see Phase 1 design doc) - but there's
 * no reason to block Phase 3 progress on Phase 6 infrastructure. This
 * entity/repository/service will be swapped for a Redis-backed
 * implementation later; CartController's API contract won't change at all,
 * because CartService is programmed against an interface (see below).
 */
@Entity
@Table(name = "cart_items", uniqueConstraints = {
        @UniqueConstraint(name = "uq_cart_user_product", columnNames = {"user_id", "product_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false)
    private Integer quantity;
}