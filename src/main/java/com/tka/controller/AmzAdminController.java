package com.tka.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tka.aop.OperationMetrics;
import com.tka.exception.AmzException;
import com.tka.service.AmzOrderService;
import com.tka.service.AmzProductService;
import com.tka.util.SessionUtil;

import jakarta.servlet.http.HttpSession;

/** Admin dashboard: products, orders and the AOP operation monitor. */
@Controller
public class AmzAdminController {

    private static final Logger log = LoggerFactory.getLogger(AmzAdminController.class);

    private final AmzProductService productService;
    private final AmzOrderService orderService;
    private final OperationMetrics metrics;

    public AmzAdminController(
            AmzProductService productService,
            AmzOrderService orderService,
            OperationMetrics metrics) {

        this.productService = productService;
        this.orderService = orderService;
        this.metrics = metrics;
    }

    @GetMapping("/admin")
    public String dashboard(HttpSession session, Model model) {

        if (!SessionUtil.isAdmin(session)) {
            return "redirect:/login";
        }

        model.addAttribute("products", productService.getAllProducts());
        model.addAttribute("orders", orderService.getAllOrders());
        model.addAttribute("operations", metrics.snapshot());

        return "admin";
    }

    @PostMapping("/admin/orders/{orderId}/status")
    public String updateOrderStatus(
            @PathVariable Long orderId,
            @RequestParam String status,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!SessionUtil.isAdmin(session)) {
            return "redirect:/login";
        }

        try {
            orderService.updateOrderStatus(orderId, status);
            redirectAttributes.addFlashAttribute("success", "Order status updated to " + status);

        } catch (AmzException | IllegalArgumentException e) {
            log.warn("Order status update refused: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/admin";
    }
}
