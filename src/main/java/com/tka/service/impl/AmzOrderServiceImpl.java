
package com.tka.service.impl;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tka.entity.AmzCart;
import com.tka.entity.AmzOrder;
import com.tka.entity.AmzOrderItem;
import com.tka.entity.AmzProduct;
import com.tka.entity.AmzUser;
import com.tka.exception.CartEmptyException;
import com.tka.exception.CustomerNotFoundException;
import com.tka.exception.OrderCancellationException;
import com.tka.exception.OrderNotFoundException;
import com.tka.exception.PaymentFailedException;
import com.tka.exception.ProductOutOfStockException;
import com.tka.repository.AmzCartRepository;
import com.tka.repository.AmzOrderRepository;
import com.tka.repository.AmzRepository;
import com.tka.service.AmzOrderService;

@Service
public class AmzOrderServiceImpl implements AmzOrderService {

    private static final Logger log = LoggerFactory.getLogger(AmzOrderServiceImpl.class);

    private static final String ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final Pattern UPI_PATTERN =
            Pattern.compile("^[\\w.\\-]{2,}@[A-Za-z]{2,}$");
    private static final Pattern CARD_PATTERN = Pattern.compile("^\\d{16}$");

    private final AmzOrderRepository orderRepository;
    private final AmzCartRepository cartRepository;
    private final AmzRepository userRepository;

    public AmzOrderServiceImpl(
            AmzOrderRepository orderRepository,
            AmzCartRepository cartRepository,
            AmzRepository userRepository) {

        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public AmzOrder placeOrder(Long userId, String paymentMethod) {

        String method = paymentMethod == null ? "" : paymentMethod.trim().toUpperCase();
        if (!("COD".equals(method) || "UPI".equals(method) || "CARD".equals(method))) {
            throw new PaymentFailedException("Please select a valid payment method");
        }

        AmzUser user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new CustomerNotFoundException("Customer not found with id " + userId));

        List<AmzCart> cartItems =
                cartRepository.findByUser_UserId(userId);

        if (cartItems.isEmpty()) {
            throw new CartEmptyException("Your cart is empty");
        }

        // 1) validate the stock of every line before changing anything
        for (AmzCart cart : cartItems) {
            AmzProduct product = cart.getProduct();

            if (product.getQuantity() <= 0) {
                throw new ProductOutOfStockException(
                        product.getProductName() + " is out of stock. Please remove it from your cart.");
            }
            if (cart.getQuantity() > product.getQuantity()) {
                throw new ProductOutOfStockException(
                        "Only " + product.getQuantity() + " unit(s) of "
                                + product.getProductName() + " available");
            }
        }

        // 2) create the order
        AmzOrder order = new AmzOrder();

        order.setOrderNumber(generateOrderNumber());
        order.setUser(user);
        order.setOrderDate(LocalDateTime.now());
        order.setStatus(AmzOrder.PLACED);
        order.setPaymentMethod(method);

        // Demo project: COD is paid on delivery, UPI / CARD must be paid on the payment page.
        order.setPaymentStatus("COD".equals(method)
                ? AmzOrder.PAYMENT_PENDING : AmzOrder.PAYMENT_UNPAID);

        double total = 0;

        for (AmzCart cart : cartItems) {
            AmzProduct product = cart.getProduct();

            AmzOrderItem item = new AmzOrderItem();
            item.setOrder(order);
            item.setProduct(product);
            item.setQuantity(cart.getQuantity());
            item.setPrice(product.getPrice());
            order.getOrderItems().add(item);

            total += product.getPrice() * cart.getQuantity();

            // reduce stock (entity is managed -> saved when the transaction commits)
            product.setQuantity(product.getQuantity() - cart.getQuantity());
        }

        order.setTotalAmount(total);

        AmzOrder savedOrder = orderRepository.save(order);

        cartRepository.deleteAll(cartItems);

        log.info("Order placed: orderNumber={}, userId={}, items={}, total={}, payment={}",
                savedOrder.getOrderNumber(), userId, cartItems.size(), total, method);

        return savedOrder;
    }

    @Override
    @Transactional
    public AmzOrder doPayment(Long userId, Long orderId, String paymentDetails) {

        AmzOrder order = getOwnedOrder(userId, orderId);

        if (AmzOrder.CANCELLED.equals(order.getStatus())) {
            throw new PaymentFailedException("A cancelled order cannot be paid");
        }
        if (AmzOrder.PAYMENT_PAID.equals(order.getPaymentStatus())) {
            throw new PaymentFailedException("This order is already paid");
        }
        if ("COD".equals(order.getPaymentMethod())) {
            throw new PaymentFailedException(
                    "Cash on Delivery orders are paid when the order is delivered");
        }

        String details = paymentDetails == null ? "" : paymentDetails.trim();

        if ("UPI".equals(order.getPaymentMethod())) {
            if (!UPI_PATTERN.matcher(details).matches()) {
                throw new PaymentFailedException("Enter a valid UPI id (example: name@bank)");
            }
        } else { // CARD
            details = details.replace(" ", "");
            if (!CARD_PATTERN.matcher(details).matches()) {
                throw new PaymentFailedException("Card number must be 16 digits");
            }
        }

        // No real payment gateway: the payment is simulated. Card details are NOT stored.
        order.setPaymentStatus(AmzOrder.PAYMENT_PAID);
        order.setPaymentReference("TXN" + randomCode(10));

        log.info("Payment successful: orderNumber={}, method={}, reference={}",
                order.getOrderNumber(), order.getPaymentMethod(), order.getPaymentReference());

        return orderRepository.save(order);
    }

    @Override
    @Transactional
    public AmzOrder cancelOrder(Long userId, Long orderId) {

        AmzOrder order = getOwnedOrder(userId, orderId);

        if (AmzOrder.CANCELLED.equals(order.getStatus())) {
            throw new OrderCancellationException("This order is already cancelled");
        }
        if (!AmzOrder.PLACED.equals(order.getStatus())) {
            throw new OrderCancellationException(
                    "Order cannot be cancelled because it is already "
                            + order.getStatus().toLowerCase());
        }

        // put the stock back
        for (AmzOrderItem item : order.getOrderItems()) {
            AmzProduct product = item.getProduct();
            product.setQuantity(product.getQuantity() + item.getQuantity());
        }

        order.setStatus(AmzOrder.CANCELLED);
        order.setPaymentStatus(AmzOrder.PAYMENT_PAID.equals(order.getPaymentStatus())
                ? AmzOrder.PAYMENT_REFUND : AmzOrder.PAYMENT_CANCELLED);

        log.info("Order cancelled: orderNumber={}, userId={}", order.getOrderNumber(), userId);

        return orderRepository.save(order);
    }

    @Override
    @Transactional
    public AmzOrder updateOrderStatus(Long orderId, String newStatus) {

        AmzOrder order = getOrderById(orderId);
        String current = order.getStatus();

        boolean allowed =
                (AmzOrder.PLACED.equals(current) && AmzOrder.SHIPPED.equals(newStatus))
                || (AmzOrder.SHIPPED.equals(current) && AmzOrder.DELIVERED.equals(newStatus));

        if (!allowed) {
            throw new IllegalArgumentException(
                    "Order cannot move from " + current + " to " + newStatus);
        }

        order.setStatus(newStatus);

        // cash is collected when the parcel is delivered
        if (AmzOrder.DELIVERED.equals(newStatus) && "COD".equals(order.getPaymentMethod())) {
            order.setPaymentStatus(AmzOrder.PAYMENT_PAID);
        }

        log.info("Order status changed: orderNumber={}, {} -> {}",
                order.getOrderNumber(), current, newStatus);

        return orderRepository.save(order);
    }

    @Override
    public List<AmzOrder> getUserOrders(Long userId) {
        return orderRepository.findByUser_UserIdOrderByOrderDateDesc(userId);
    }

    @Override
    public List<AmzOrder> getAllOrders() {
        return orderRepository.findAllByOrderByOrderDateDesc();
    }

    @Override
    public AmzOrder getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found with id " + orderId));
    }

    @Override
    public AmzOrder getOrderByOrderNumber(String orderNumber) {
        return orderRepository.findByOrderNumber(
                orderNumber == null ? "" : orderNumber.trim().toUpperCase())
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found: " + orderNumber));
    }

    // ---------------------------------------------------------------- helpers

    /** Returns the order only if it belongs to the user (otherwise "not found"). */
    private AmzOrder getOwnedOrder(Long userId, Long orderId) {
        AmzOrder order = getOrderById(orderId);

        if (!order.getUser().getUserId().equals(userId)) {
            throw new OrderNotFoundException("Order not found with id " + orderId);
        }
        return order;
    }

    /** Unique order id such as AMZ20261206-K7Q2ZP. */
    private String generateOrderNumber() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String number;
        do {
            number = "AMZ" + datePart + "-" + randomCode(6);
        } while (orderRepository.existsByOrderNumber(number));
        return number;
    }

    private String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ID_CHARS.charAt(RANDOM.nextInt(ID_CHARS.length())));
        }
        return sb.toString();
    }
}
