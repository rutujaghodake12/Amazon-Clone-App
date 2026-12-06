
package com.tka.service.impl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tka.entity.AmzCart;
import com.tka.entity.AmzProduct;
import com.tka.entity.AmzUser;
import com.tka.exception.CustomerNotFoundException;
import com.tka.exception.InvalidQuantityException;
import com.tka.exception.ProductNotFoundException;
import com.tka.exception.ProductOutOfStockException;
import com.tka.repository.AmzCartRepository;
import com.tka.repository.AmzProductRepository;
import com.tka.repository.AmzRepository;
import com.tka.service.AmzCartService;

@Service
public class AmzCartServiceImpl implements AmzCartService {

    private static final Logger log = LoggerFactory.getLogger(AmzCartServiceImpl.class);

    private final AmzCartRepository cartRepository;
    private final AmzProductRepository productRepository;
    private final AmzRepository userRepository;

    public AmzCartServiceImpl(
            AmzCartRepository cartRepository,
            AmzProductRepository productRepository,
            AmzRepository userRepository) {

        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public AmzCart addToCart(Long userId, Long productId) {

        AmzUser user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new CustomerNotFoundException("Customer not found with id " + userId));

        AmzProduct product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException("Product not found with id " + productId));

        if (product.getQuantity() <= 0) {
            throw new ProductOutOfStockException(
                    product.getProductName() + " is out of stock");
        }

        // one row per (user, product): an existing row only gets its quantity increased
        AmzCart cart = cartRepository
                .findByUser_UserIdAndProduct_ProductId(userId, productId)
                .orElse(null);

        if (cart == null) {
            cart = new AmzCart();
            cart.setUser(user);
            cart.setProduct(product);
            cart.setQuantity(1);
        } else {
            if (cart.getQuantity() >= product.getQuantity()) {
                throw new ProductOutOfStockException(
                        "Only " + product.getQuantity() + " unit(s) of "
                                + product.getProductName() + " available");
            }
            cart.setQuantity(cart.getQuantity() + 1);
        }

        return cartRepository.save(cart);
    }

    @Override
    public List<AmzCart> getCartItems(Long userId) {
        return cartRepository.findByUser_UserId(userId);
    }

    @Override
    @Transactional
    public void removeFromCart(Long userId, Long productId) {
        cartRepository.deleteByUser_UserIdAndProduct_ProductId(
                userId, productId);
    }

    @Override
    @Transactional
    public AmzCart updateQuantity(Long userId, Long cartId, int quantity) {

        if (quantity <= 0) {
            throw new InvalidQuantityException("Quantity must be at least 1");
        }

        AmzCart cart = cartRepository.findById(cartId)
                .filter(c -> c.getUser().getUserId().equals(userId))
                .orElseThrow(() ->
                        new IllegalArgumentException("Cart item not found"));

        AmzProduct product = cart.getProduct();

        if (product.getQuantity() <= 0) {
            throw new ProductOutOfStockException(
                    product.getProductName() + " is out of stock");
        }

        if (quantity > product.getQuantity()) {
            throw new ProductOutOfStockException(
                    "Only " + product.getQuantity() + " unit(s) of "
                            + product.getProductName() + " available");
        }

        cart.setQuantity(quantity);

        return cartRepository.save(cart);
    }

    @Override
    public double getCartTotal(Long userId) {

        return getCartItems(userId).stream()
                .mapToDouble(AmzCart::getSubtotal)
                .sum();
    }

    @Override
    public int getCartCount(Long userId) {
        return (int) cartRepository.countByUser_UserId(userId);
    }
}
