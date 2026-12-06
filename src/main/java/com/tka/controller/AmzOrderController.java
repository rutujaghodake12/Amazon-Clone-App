
package com.tka.controller;

import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tka.entity.AmzOrder;
import com.tka.exception.AmzException;
import com.tka.exception.OrderNotFoundException;
import com.tka.exception.PaymentFailedException;
import com.tka.service.AmzCartService;
import com.tka.service.AmzOrderService;
import com.tka.util.SessionUtil;

import jakarta.servlet.http.HttpSession;

@Controller
public class AmzOrderController {

    private static final Logger log = LoggerFactory.getLogger(AmzOrderController.class);

    private static final Pattern EXPIRY_PATTERN = Pattern.compile("^(0[1-9]|1[0-2])/\\d{2}$");
    private static final Pattern CVV_PATTERN = Pattern.compile("^\\d{3,4}$");

    private final AmzOrderService orderService;
    private final AmzCartService cartService;

    public AmzOrderController(
            AmzOrderService orderService,
            AmzCartService cartService) {

        this.orderService = orderService;
        this.cartService = cartService;
    }

    // Display checkout page
    @GetMapping("/checkout")
    public String checkout(
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        if (cartService.getCartItems(userId).isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Your cart is empty");
            return "redirect:/cart";
        }

        fillCheckoutModel(userId, model);

        return "checkout";
    }

    // Place order
    @PostMapping("/place-order")
    public String placeOrder(
            @RequestParam String paymentMethod,
            HttpSession session,
            Model model) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        try {
            AmzOrder order = orderService.placeOrder(userId, paymentMethod);

            // online payments continue on the payment page, COD goes straight to the bill
            if (AmzOrder.PAYMENT_UNPAID.equals(order.getPaymentStatus())) {
                return "redirect:/payment/" + order.getOrderId();
            }
            return "redirect:/bill/" + order.getOrderId();

        } catch (AmzException | IllegalArgumentException e) {

            model.addAttribute("error", e.getMessage());
            fillCheckoutModel(userId, model);

            return "checkout";
        }
    }

    // Payment page (UPI / Card demo)
    @GetMapping("/payment/{orderId}")
    public String paymentPage(
            @PathVariable Long orderId,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        AmzOrder order = getOwnedOrder(userId, orderId);

        if (!order.isPaymentDue()) {
            redirectAttributes.addFlashAttribute("error",
                    "No payment is due for this order");
            return "redirect:/bill/" + orderId;
        }

        model.addAttribute("order", order);
        return "payment";
    }

    // Process the payment -> doPayment()
    @PostMapping("/payment/{orderId}")
    public String pay(
            @PathVariable Long orderId,
            @RequestParam(required = false) String upiId,
            @RequestParam(required = false) String cardNumber,
            @RequestParam(required = false) String expiry,
            @RequestParam(required = false) String cvv,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        try {
            AmzOrder order = getOwnedOrder(userId, orderId);
            String details;

            if ("UPI".equals(order.getPaymentMethod())) {
                details = upiId;
            } else {
                if (expiry == null || !EXPIRY_PATTERN.matcher(expiry.trim()).matches()) {
                    throw new PaymentFailedException("Enter the card expiry as MM/YY");
                }
                if (cvv == null || !CVV_PATTERN.matcher(cvv.trim()).matches()) {
                    throw new PaymentFailedException("Enter a valid 3 or 4 digit CVV");
                }
                details = cardNumber;
            }

            orderService.doPayment(userId, orderId, details);

            redirectAttributes.addFlashAttribute("success", "Payment successful");
            return "redirect:/bill/" + orderId;

        } catch (OrderNotFoundException e) {
            throw e;

        } catch (AmzException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/payment/" + orderId;
        }
    }

    // Display bill
    @GetMapping("/bill/{orderId}")
    public String viewBill(
            @PathVariable Long orderId,
            HttpSession session,
            Model model) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        // Users can only view their own bills (admin may view all).
        AmzOrder order = SessionUtil.isAdmin(session)
                ? orderService.getOrderById(orderId)
                : getOwnedOrder(userId, orderId);

        model.addAttribute("order", order);

        return "bill";
    }

    // Order history / tracking
    @GetMapping("/orders")
    public String orders(
            @RequestParam(required = false) String orderNumber,
            HttpSession session,
            Model model) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        List<AmzOrder> orders;

        if (orderNumber != null && !orderNumber.trim().isEmpty()) {
            // track one order by its order id
            try {
                AmzOrder order = orderService.getOrderByOrderNumber(orderNumber);
                orders = order.getUser().getUserId().equals(userId)
                        ? List.of(order) : Collections.<AmzOrder>emptyList();
            } catch (OrderNotFoundException e) {
                orders = Collections.emptyList();
            }
            model.addAttribute("trackedNumber", orderNumber.trim());
        } else {
            orders = orderService.getUserOrders(userId);
        }

        model.addAttribute("orders", orders);

        return "orders";
    }

    // Cancel order
    @PostMapping("/orders/{orderId}/cancel")
    public String cancelOrder(
            @PathVariable Long orderId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        try {
            AmzOrder order = orderService.cancelOrder(userId, orderId);
            redirectAttributes.addFlashAttribute("success",
                    "Order " + order.getOrderNumber() + " has been cancelled");

        } catch (AmzException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/orders";
    }

    // ---------------------------------------------------------------- helpers

    private AmzOrder getOwnedOrder(Long userId, Long orderId) {
        AmzOrder order = orderService.getOrderById(orderId);

        if (!order.getUser().getUserId().equals(userId)) {
            log.warn("User {} tried to open order {} of another customer", userId, orderId);
            throw new OrderNotFoundException("Order not found with id " + orderId);
        }
        return order;
    }

    private void fillCheckoutModel(Long userId, Model model) {
        model.addAttribute("cartItems", cartService.getCartItems(userId));
        model.addAttribute("total", cartService.getCartTotal(userId));
    }
}
