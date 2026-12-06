
package com.tka.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tka.exception.AmzException;
import com.tka.service.AmzCartService;
import com.tka.util.SessionUtil;

import jakarta.servlet.http.HttpSession;

@Controller
public class AmzCartController {

    private static final Logger log = LoggerFactory.getLogger(AmzCartController.class);

    private final AmzCartService cartService;

    public AmzCartController(AmzCartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping("/add-to-cart/{productId}")
    public String addToCart(
            @PathVariable Long productId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            log.debug("Add to cart refused, user is not logged in");
            return "redirect:/login";
        }

        try {
            cartService.addToCart(userId, productId);
            redirectAttributes.addFlashAttribute("success", "Product added to your cart");
            return "redirect:/cart";

        } catch (AmzException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/products";
        }
    }

    // View cart
    @GetMapping("/cart")
    public String viewCart(HttpSession session, Model model) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        model.addAttribute("cartItems",
                cartService.getCartItems(userId));

        model.addAttribute("total",
                cartService.getCartTotal(userId));

        return "cart";
    }

    // Remove product from cart
    @PostMapping("/remove-from-cart/{productId}")
    public String removeFromCart(
            @PathVariable Long productId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        cartService.removeFromCart(userId, productId);
        redirectAttributes.addFlashAttribute("success", "Product removed from your cart");

        return "redirect:/cart";
    }

    // Update cart quantity (+ / - buttons)
    @PostMapping("/update-cart/{cartId}")
    public String updateQuantity(
            @PathVariable Long cartId,
            @RequestParam int quantity,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        try {
            cartService.updateQuantity(userId, cartId, quantity);

        } catch (AmzException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/cart";
    }
}
