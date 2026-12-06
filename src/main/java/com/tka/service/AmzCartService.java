
package com.tka.service;

import java.util.List;

import com.tka.entity.AmzCart;

public interface AmzCartService {

    AmzCart addToCart(Long userId, Long productId);

    List<AmzCart> getCartItems(Long userId);

    void removeFromCart(Long userId, Long productId);

    /** Sets the quantity of one cart line (the line must belong to the user). */
    AmzCart updateQuantity(Long userId, Long cartId, int quantity);

    double getCartTotal(Long userId);

    /** Number of different products in the cart (shown as the navbar badge). */
    int getCartCount(Long userId);
}
