
package com.tka.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "amz_order_items")
public class AmzOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderItemId;

    @ManyToOne
    @JoinColumn(name = "order_id", nullable = false)
    private AmzOrder order;

    @ManyToOne
    @JoinColumn(name = "product_id", nullable = false)
    private AmzProduct product;

    private int quantity;

    private double price;

    public AmzOrderItem() {
    }

    public Long getOrderItemId() {
        return orderItemId;
    }

    public void setOrderItemId(Long orderItemId) {
        this.orderItemId = orderItemId;
    }

    public AmzOrder getOrder() {
        return order;
    }

    public void setOrder(AmzOrder order) {
        this.order = order;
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

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public double getSubtotal() {
        return price * quantity;
    }
}
