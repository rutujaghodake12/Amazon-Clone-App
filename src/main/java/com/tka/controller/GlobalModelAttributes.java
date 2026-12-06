package com.tka.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.tka.service.AmzCartService;
import com.tka.util.SessionUtil;

import jakarta.servlet.http.HttpSession;

/** Adds the cart item count (navbar badge) to every page rendered by the MVC controllers. */
@ControllerAdvice(assignableTypes = {
        AmzController.class,
        AmzProductController.class,
        AmzCartController.class,
        AmzOrderController.class,
        AmzAdminController.class })
public class GlobalModelAttributes {

    private final AmzCartService cartService;

    public GlobalModelAttributes(AmzCartService cartService) {
        this.cartService = cartService;
    }

    @ModelAttribute("cartCount")
    public Integer cartCount(HttpSession session) {
        Long userId = SessionUtil.getUserId(session);
        return userId == null ? 0 : cartService.getCartCount(userId);
    }
}
