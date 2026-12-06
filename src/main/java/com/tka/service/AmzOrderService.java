
package com.tka.service;

import java.util.List;

import com.tka.entity.AmzOrder;

public interface AmzOrderService {

    /** Creates an order from the cart, reduces stock and empties the cart. */
    AmzOrder placeOrder(Long userId, String paymentMethod);

    /** Processes the (demo) online payment of an order. */
    AmzOrder doPayment(Long userId, Long orderId, String paymentDetails);

    /** Cancels an order that is not shipped yet and puts the stock back. */
    AmzOrder cancelOrder(Long userId, Long orderId);

    /** Admin: PLACED -> SHIPPED -> DELIVERED. */
    AmzOrder updateOrderStatus(Long orderId, String newStatus);

    List<AmzOrder> getUserOrders(Long userId);

    List<AmzOrder> getAllOrders();

    AmzOrder getOrderById(Long orderId);

    AmzOrder getOrderByOrderNumber(String orderNumber);
}
