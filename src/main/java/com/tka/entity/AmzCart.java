
package com.tka.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "cart_items",
       uniqueConstraints = @UniqueConstraint(
               columnNames = { "user_id", "product_id" }))
public class AmzCart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long cartId;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private AmzUser user;

    @ManyToOne
    @JoinColumn(name = "product_id", nullable = false)
    private AmzProduct product;

    private int quantity;

    public AmzCart() {
    }

    public Long getCartId() {
        return cartId;
    }

    public void setCartId(Long cartId) {
        this.cartId = cartId;
    }

    public AmzUser getUser() {
        return user;
    }

    public void setUser(AmzUser user) {
        this.user = user;
    }

    public AmzProduct getProduct() {
        return product;
    }

    public void setProduct(AmzProduct product) {
        this.product = product;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    /** Price of this single cart line = unit price x quantity. */
    public double getSubtotal() {
        return product.getPrice() * quantity;
    }
}
