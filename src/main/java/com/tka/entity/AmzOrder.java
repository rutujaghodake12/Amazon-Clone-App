
package com.tka.entity;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

@Entity
@Table(name = "amz_orders")
public class AmzOrder {

    // ---- order status values ----
    public static final String PLACED = "PLACED";
    public static final String SHIPPED = "SHIPPED";
    public static final String DELIVERED = "DELIVERED";
    public static final String CANCELLED = "CANCELLED";

    // ---- payment status values ----
    public static final String PAYMENT_PENDING = "PENDING";   // COD, pay on delivery
    public static final String PAYMENT_UNPAID = "UNPAID";     // online payment not done yet
    public static final String PAYMENT_PAID = "PAID";
    public static final String PAYMENT_REFUND = "REFUND_INITIATED";
    public static final String PAYMENT_CANCELLED = "CANCELLED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;

    /** Human friendly unique order id, e.g. AMZ20261206-K7Q2ZP */
    @Column(unique = true, length = 30)
    private String orderNumber;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private AmzUser user;

    private LocalDateTime orderDate;

    private double totalAmount;

    private String status;

    private String paymentMethod;

    private String paymentStatus;

    /** Transaction reference of an online payment. */
    private String paymentReference;

    @OneToMany(mappedBy = "order",
            cascade = CascadeType.ALL,
            orphanRemoval = true)
    private List<AmzOrderItem> orderItems = new ArrayList<>();

    public AmzOrder() {
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public AmzUser getUser() {
        return user;
    }

    public void setUser(AmzUser user) {
        this.user = user;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDateTime orderDate) {
        this.orderDate = orderDate;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public List<AmzOrderItem> getOrderItems() {
        return orderItems;
    }

    public void setOrderItems(List<AmzOrderItem> orderItems) {
        this.orderItems = orderItems;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }

    // ---- helpers used by the JSP pages ----

    public String getFormattedOrderDate() {
        return orderDate == null ? ""
                : orderDate.format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"));
    }

    /** An order can only be cancelled before it is shipped. */
    public boolean isCancellable() {
        return PLACED.equals(status);
    }

    /** True when an online payment is still due. */
    public boolean isPaymentDue() {
        return PAYMENT_UNPAID.equals(paymentStatus) && !CANCELLED.equals(status);
    }
}
