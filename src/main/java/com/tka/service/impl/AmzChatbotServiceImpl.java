package com.tka.service.impl;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.tka.dto.ChatResponse;
import com.tka.dto.ChatResponse.ProductLink;
import com.tka.entity.AmzCart;
import com.tka.entity.AmzOrder;
import com.tka.entity.AmzProduct;
import com.tka.exception.AmzException;
import com.tka.service.AmzCartService;
import com.tka.service.AmzChatbotService;
import com.tka.service.AmzOrderService;
import com.tka.service.AmzProductService;

/**
 * Virtual Shopping Assistant.
 *
 * Works completely offline with intent rules over the real database (cart, orders,
 * products) and the store FAQ. When chatbot.ai.enabled=true and an API key is
 * configured, the question plus the same facts are sent to Claude to phrase the
 * answer; on any problem the rule based answer is used.
 */
@Service
public class AmzChatbotServiceImpl implements AmzChatbotService {

    private static final Logger log = LoggerFactory.getLogger(AmzChatbotServiceImpl.class);

    private static final String RUPEE = "\u20B9";

    // ---- store policies (edit here, used by the rule based answers and the AI prompt) ----
    private static final String CANCELLATION_POLICY =
            "Cancellation policy: you can cancel an order while its status is PLACED "
            + "(before it is shipped). Open My Orders and press Cancel Order. The stock is "
            + "released and, if you already paid online, a refund is initiated. Once an order "
            + "is SHIPPED or DELIVERED it can no longer be cancelled.";

    private static final String RETURN_POLICY =
            "Return policy: an item that has been DELIVERED can be returned within 7 days if it "
            + "is unused and in its original packaging. Refunds for returns go back to the "
            + "original payment method. Contact support with your Order ID to start a return.";

    private static final String DELIVERY_INFO =
            "Delivery: orders are normally shipped within 1-2 days and delivered in 3-7 days. "
            + "Delivery is free in this demo store.";

    private static final String PAYMENT_INFO =
            "Payment methods: Cash on Delivery (pay when the parcel arrives), UPI and "
            + "Debit/Credit card (demo payment page, no real money is charged).";

    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "show", "find", "search", "looking", "look", "for", "the", "and", "any", "please",
            "recommend", "suggest", "want", "need", "buy", "with", "have", "you", "your",
            "some", "me", "can", "get", "best", "good", "cheap", "cheapest", "under", "below",
            "less", "than", "upto", "within", "price", "cost", "products", "product", "item",
            "items", "available", "availability", "stock", "what", "which", "are", "there",
            "is", "do", "does", "all", "list", "about", "tell", "give", "rupees", "rs", "inr",
            "expensive", "costliest", "max", "maximum", "from", "this", "that", "how", "much"));

    private static final Pattern ORDER_NUMBER =
            Pattern.compile("(?i)\\bAMZ\\d{8}-[A-Z0-9]{6}\\b");

    private static final Pattern MAX_PRICE = Pattern.compile(
            "(?:under|below|less than|upto|up to|within|max|maximum)\\s*(?:rs\\.?|inr|\\u20B9)?\\s*(\\d+)");

    private final AmzProductService productService;
    private final AmzCartService cartService;
    private final AmzOrderService orderService;

    private final boolean aiEnabled;
    private final String apiKey;
    private final String model;
    private final RestClient restClient;

    public AmzChatbotServiceImpl(
            AmzProductService productService,
            AmzCartService cartService,
            AmzOrderService orderService,
            @Value("${chatbot.ai.enabled:false}") boolean aiEnabled,
            @Value("${chatbot.ai.api-key:}") String apiKey,
            @Value("${chatbot.ai.model:claude-haiku-5-5}") String model) {

        this.productService = productService;
        this.cartService = cartService;
        this.orderService = orderService;
        this.aiEnabled = aiEnabled;
        this.apiKey = apiKey;
        this.model = model;

        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.restClient = RestClient.builder().requestFactory(factory).build();

        log.info("Chatbot started (AI phrasing {})",
                aiEnabled && !apiKey.isBlank() ? "ENABLED" : "disabled - rule based answers");
    }

    // ================================================================== entry point

    @Override
    public ChatResponse chat(Long userId, String message) {

        String text = message == null ? "" : message.trim();
        log.debug("Chatbot question (userId={}): {}", userId, text);

        ChatResponse ruleBased = ruleBasedReply(userId, text);

        if (aiEnabled && !apiKey.isBlank() && !text.isEmpty()) {
            try {
                String aiText = askClaude(userId, text);
                if (aiText != null && !aiText.isBlank()) {
                    return new ChatResponse(aiText.trim(), ruleBased.products(), ruleBased.suggestions());
                }
            } catch (Exception e) {
                log.warn("AI call failed, using the rule based answer: {}", e.getMessage());
            }
        }

        return ruleBased;
    }

    // ================================================================== rule engine

    private ChatResponse ruleBasedReply(Long userId, String text) {

        if (text.isEmpty()) {
            return helpReply();
        }

        String lower = text.toLowerCase(Locale.ROOT);

        Matcher orderMatcher = ORDER_NUMBER.matcher(text);
        if (orderMatcher.find()) {
            return orderByNumber(userId, orderMatcher.group().toUpperCase(Locale.ROOT));
        }

        if (lower.matches("^(hi+|hello+|hey+|namaste|good (morning|afternoon|evening))\\b.{0,20}$")) {
            return reply("Hello! I'm your virtual shopping assistant. I can help with your cart, "
                    + "checkout, orders, returns and finding products. What would you like to do?",
                    "Show my cart", "Track my order", "Return policy", "Find a laptop");
        }

        if (containsAny(lower, "thank", "thanks")) {
            return reply("You're welcome! Anything else I can help you with?",
                    "Show my cart", "Track my order");
        }

        if (containsAny(lower, "bye", "goodbye")) {
            return reply("Goodbye! Happy shopping.");
        }

        // ---- troubleshooting
        if (containsAny(lower, "not working", "doesn't work", "does not work", "error", "problem",
                "issue", "unable", "can't", "cannot", "failed", "stuck", "not loading", "trouble",
                "troubleshoot")
                && !containsAny(lower, "cancel", "return", "refund")) {
            return troubleshoot(lower);
        }

        // ---- cart assistance
        if (lower.matches(".*\\bhow\\b.*") && lower.matches(".*\\badd\\b.*")) {
            return reply("To add a product: open Products, press \"Add to Cart\" on the product (you "
                    + "must be logged in). Then open Cart to change the quantity with the + / - buttons "
                    + "or remove the item.", "Show my cart", "How do I checkout?");
        }
        if (containsAny(lower, "cart", "basket")) {
            return containsAny(lower, "total", "how much", "price", "cost", "amount", "bill", "pay")
                    ? cartTotal(userId) : cartSummary(userId);
        }

        // ---- checkout / payment
        if (containsAny(lower, "checkout", "check out", "place order", "place an order", "how to buy",
                "how do i buy", "how to order", "how do i order", "payment", "pay ", "upi",
                "cash on delivery", "debit", "credit") || lower.matches(".*\\bcod\\b.*")) {
            return checkoutHelp();
        }

        // ---- policies
        if (containsAny(lower, "cancel", "return", "refund", "replace", "exchange")) {
            StringBuilder sb = new StringBuilder();
            if (containsAny(lower, "cancel")) {
                sb.append(CANCELLATION_POLICY);
            }
            if (containsAny(lower, "return", "refund", "replace", "exchange")) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(RETURN_POLICY);
            }
            return reply(sb.toString(), "Track my order", "Cancel an order");
        }

        if (containsAny(lower, "shipping", "delivery time", "delivery charge", "how long", "when will")) {
            return reply(DELIVERY_INFO, "Track my order", "Payment methods");
        }

        // ---- order status
        if (containsAny(lower, "order", "track", "status", "shipped", "deliver", "dispatch", "parcel", "package")) {
            return orderList(userId);
        }

        // ---- account
        if (containsAny(lower, "password", "login", "log in", "sign in", "register", "sign up",
                "profile", "account", "email")) {
            return reply("Account help:\n"
                    + "- New customer? Use Register on the home page.\n"
                    + "- Change your name, phone or address on the Profile page.\n"
                    + "- To change your password open Profile > Change Password: enter the old "
                    + "password, then the new one twice (min. 8 characters with a letter and a digit).\n"
                    + "I can never see or ask for your password.",
                    "Troubleshoot login", "Show my cart");
        }

        if (lower.contains("categor")) {
            List<String> categories = productService.getCategories();
            return reply(categories.isEmpty()
                    ? "There are no product categories yet."
                    : "We sell products in these categories: " + String.join(", ", categories)
                            + ". Use the category filter on the Products page.");
        }

        // ---- products (also the fallback when a product word is recognised)
        ChatResponse products = productSearch(lower);
        if (products != null) {
            return products;
        }

        return helpReply();
    }

    // ------------------------------------------------------------------ cart

    private ChatResponse cartSummary(Long userId) {

        if (userId == null) {
            return reply("Please log in to see your cart. After logging in I can list your items "
                    + "and calculate the total.", "Payment methods");
        }

        List<AmzCart> items = cartService.getCartItems(userId);

        if (items.isEmpty()) {
            return reply("Your cart is empty. Browse the Products page and press \"Add to Cart\".",
                    "Find a laptop", "Show categories");
        }

        StringBuilder sb = new StringBuilder("You have " + items.size() + " product(s) in your cart:\n");
        for (AmzCart item : items) {
            sb.append("- ").append(item.getProduct().getProductName())
              .append(" x ").append(item.getQuantity())
              .append(" = ").append(money(item.getSubtotal())).append('\n');

            if (item.getQuantity() > item.getProduct().getQuantity()) {
                sb.append("  (only ").append(item.getProduct().getQuantity())
                  .append(" in stock - please reduce the quantity)\n");
            }
        }
        sb.append("Cart total: ").append(money(cartService.getCartTotal(userId)));

        return reply(sb.toString(), "Explain my cart total", "How do I checkout?");
    }

    private ChatResponse cartTotal(Long userId) {

        if (userId == null) {
            return reply("Please log in so I can calculate your cart total.");
        }

        List<AmzCart> items = cartService.getCartItems(userId);

        if (items.isEmpty()) {
            return reply("Your cart is empty, so the total is " + money(0) + ".");
        }

        StringBuilder sb = new StringBuilder("Here is how your total is calculated "
                + "(unit price x quantity for every product, then added together):\n");
        for (AmzCart item : items) {
            sb.append("- ").append(item.getProduct().getProductName()).append(": ")
              .append(money(item.getProduct().getPrice())).append(" x ").append(item.getQuantity())
              .append(" = ").append(money(item.getSubtotal())).append('\n');
        }
        sb.append("Total payable: ").append(money(cartService.getCartTotal(userId)))
          .append("\nThere are no extra delivery charges or taxes in this demo store.");

        return reply(sb.toString(), "How do I checkout?", "Payment methods");
    }

    private ChatResponse checkoutHelp() {
        return reply("Checkout steps:\n"
                + "1. Check your items and quantities in Cart.\n"
                + "2. Press \"Proceed to Checkout\".\n"
                + "3. Review the order and choose a payment method.\n"
                + "4. Press \"Place Your Order\". For UPI / Card you then complete the payment page; "
                + "Cash on Delivery needs no payment now.\n"
                + "5. You get an Order ID and a bill. Track it under My Orders.\n\n" + PAYMENT_INFO,
                "Show my cart", "Return policy", "Track my order");
    }

    // ---------------------------------------------------------------- orders

    private ChatResponse orderList(Long userId) {

        if (userId == null) {
            return reply("Please log in to see your orders. Order status meanings:\n" + statusLegend(),
                    "Return policy");
        }

        List<AmzOrder> orders = orderService.getUserOrders(userId);

        if (orders.isEmpty()) {
            return reply("You have not placed any orders yet.", "Find a laptop", "Show categories");
        }

        StringBuilder sb = new StringBuilder("Your latest orders:\n");
        orders.stream().limit(3).forEach(o ->
                sb.append("- ").append(o.getOrderNumber()).append(": ").append(o.getStatus())
                  .append(", ").append(money(o.getTotalAmount()))
                  .append(", payment ").append(o.getPaymentStatus()).append('\n'));
        sb.append("\nWhat the statuses mean:\n").append(statusLegend())
          .append("\nSend me an Order ID for more details.");

        return reply(sb.toString(), "Cancellation policy", "Return policy");
    }

    private ChatResponse orderByNumber(Long userId, String orderNumber) {

        if (userId == null) {
            return reply("Please log in to look up an order.");
        }

        try {
            AmzOrder order = orderService.getOrderByOrderNumber(orderNumber);

            if (!order.getUser().getUserId().equals(userId)) {
                return reply("I couldn't find order " + orderNumber + " on your account.");
            }

            StringBuilder sb = new StringBuilder("Order ").append(order.getOrderNumber()).append('\n')
                    .append("Status: ").append(order.getStatus()).append(" - ")
                    .append(statusMeaning(order.getStatus())).append('\n')
                    .append("Items: ").append(order.getOrderItems().size())
                    .append(", total ").append(money(order.getTotalAmount())).append('\n')
                    .append("Payment: ").append(order.getPaymentMethod())
                    .append(" (").append(order.getPaymentStatus()).append(')');

            if (order.isCancellable()) {
                sb.append("\nYou can still cancel it from My Orders.");
            }
            if (order.isPaymentDue()) {
                sb.append("\nPayment is still due - open the order's bill and press Pay Now.");
            }
            return reply(sb.toString(), "Cancellation policy", "Return policy");

        } catch (AmzException e) {
            return reply("I couldn't find order " + orderNumber + ". Please check the Order ID "
                    + "(example: AMZ20261206-K7Q2ZP).");
        }
    }

    private String statusLegend() {
        return "- PLACED: " + statusMeaning("PLACED") + "\n"
                + "- SHIPPED: " + statusMeaning("SHIPPED") + "\n"
                + "- DELIVERED: " + statusMeaning("DELIVERED") + "\n"
                + "- CANCELLED: " + statusMeaning("CANCELLED");
    }

    private String statusMeaning(String status) {
        switch (status) {
            case "PLACED":    return "order confirmed and being prepared; it can still be cancelled";
            case "SHIPPED":   return "on its way to you; it can no longer be cancelled";
            case "DELIVERED": return "delivered to you; returns are possible within 7 days";
            case "CANCELLED": return "cancelled; any online payment is refunded";
            default:          return "status unknown";
        }
    }

    // ------------------------------------------------------------ troubleshooting

    private ChatResponse troubleshoot(String lower) {

        if (containsAny(lower, "login", "log in", "password", "sign in")) {
            return reply("Login problems:\n- Check the email and password (the password is case sensitive).\n"
                    + "- Make sure you registered with this email.\n"
                    + "- If you know your password you can change it on the Profile page after logging in.\n"
                    + "- Still stuck? Register a new account or contact support.");
        }
        if (containsAny(lower, "cart", "add")) {
            return reply("If a product cannot be added to the cart:\n- You must be logged in.\n"
                    + "- The product may be out of stock, or you already have all available units in the cart.\n"
                    + "- Refresh the page and try again.");
        }
        if (containsAny(lower, "payment", "pay", "upi", "card")) {
            return reply("Payment problems:\n- UPI id must look like name@bank.\n"
                    + "- Card number must have 16 digits, expiry as MM/YY and a 3-4 digit CVV.\n"
                    + "- If a payment page says it is already paid, check My Orders.\n"
                    + "- Cash on Delivery needs no online payment.");
        }
        if (containsAny(lower, "order", "checkout", "place")) {
            return reply("If an order cannot be placed:\n- Your cart must not be empty.\n"
                    + "- A product in the cart may have run out of stock - lower the quantity or remove it.\n"
                    + "- Choose a payment method before pressing Place Your Order.");
        }
        return reply("Basic troubleshooting: refresh the page, log out and log in again, and check that "
                + "the product is in stock. Tell me what you were trying to do (login, cart, payment or "
                + "order) and I'll give you specific steps.",
                "Troubleshoot login", "Troubleshoot payment");
    }

    // ------------------------------------------------------------------ products

    /** @return a reply, or null when nothing in the message looks like a product request */
    private ChatResponse productSearch(String lower) {

        boolean asksProducts = containsAny(lower, "show", "find", "search", "looking", "recommend",
                "suggest", "buy", "want", "need", "cheap", "best", "under", "below", "price",
                "products", "available", "stock", "have");

        List<String> tokens = new ArrayList<>();
        for (String raw : lower.split("[^a-z0-9]+")) {
            if (raw.length() >= 3 && !STOP_WORDS.contains(raw) && !raw.matches("\\d+")) {
                tokens.add(raw.endsWith("s") && raw.length() > 3 ? raw.substring(0, raw.length() - 1) : raw);
            }
        }

        Double maxPrice = null;
        Matcher m = MAX_PRICE.matcher(lower);
        if (m.find()) {
            maxPrice = Double.valueOf(m.group(1));
        }

        List<AmzProduct> all = productService.getAllProducts();
        List<AmzProduct> matches = new ArrayList<>();

        for (AmzProduct p : all) {
            String haystack = (p.getProductName() + " " + p.getCategory()).toLowerCase(Locale.ROOT);
            boolean nameMatch = tokens.isEmpty();
            for (String t : tokens) {
                if (haystack.contains(t)) {
                    nameMatch = true;
                    break;
                }
            }
            if (nameMatch && (maxPrice == null || p.getPrice() <= maxPrice)) {
                matches.add(p);
            }
        }

        // no product word and no explicit request -> not a product question
        if (tokens.isEmpty() && !asksProducts) {
            return null;
        }
        // a word that matches nothing and no explicit request -> not a product question
        if (matches.isEmpty() && !asksProducts) {
            return null;
        }

        if (containsAny(lower, "expensive", "costliest", "premium")) {
            matches.sort(Comparator.comparingDouble(AmzProduct::getPrice).reversed());
        } else {
            matches.sort(Comparator.comparingDouble(AmzProduct::getPrice));
        }

        if (matches.isEmpty()) {
            List<String> categories = productService.getCategories();
            return reply("I couldn't find a matching product"
                    + (maxPrice != null ? " under " + money(maxPrice) : "") + ". "
                    + (categories.isEmpty() ? "" : "Try one of these categories: "
                            + String.join(", ", categories) + "."),
                    "Show categories");
        }

        List<ProductLink> links = new ArrayList<>();
        StringBuilder sb = new StringBuilder("I found " + matches.size() + " product(s)"
                + (maxPrice != null ? " under " + money(maxPrice) : "") + ":\n");

        matches.stream().limit(5).forEach(p -> {
            sb.append("- ").append(p.getProductName()).append(" - ").append(money(p.getPrice()))
              .append(p.isInStock() ? " (" + p.getQuantity() + " in stock)" : " (out of stock)")
              .append('\n');
            links.add(new ChatResponse.ProductLink(p.getProductId(), p.getProductName(),
                    money(p.getPrice()), "/product/" + p.getProductId()));
        });

        if (matches.size() > 5) {
            sb.append("...and ").append(matches.size() - 5).append(" more on the Products page.");
        }

        return new ChatResponse(sb.toString().trim(), links, List.of("Show my cart", "Show categories"));
    }

    // ------------------------------------------------------------------ AI layer

    private String askClaude(Long userId, String question) {

        String system = "You are the virtual shopping assistant of the AMZ Clone online store. "
                + "Answer in at most 120 words and only about shopping: products, the customer's cart, "
                + "checkout, orders, delivery, returns, cancellations and basic troubleshooting. "
                + "Use ONLY the facts below. If the facts do not contain the answer, say so politely and "
                + "suggest contacting support. Never ask for or repeat passwords or card numbers. "
                + "Prices are in Indian rupees (" + RUPEE + ").\n\n"
                + "STORE POLICIES:\n" + CANCELLATION_POLICY + "\n" + RETURN_POLICY + "\n"
                + DELIVERY_INFO + "\n" + PAYMENT_INFO + "\nOrder statuses:\n" + statusLegend() + "\n\n"
                + "CUSTOMER CONTEXT:\n" + buildContext(userId);

        Map<String, Object> body = Map.<String, Object>of(
                "model", model,
                "max_tokens", 400,
                "system", system,
                "messages", List.of(Map.of("role", "user", "content", question)));

        Map<String, Object> response = restClient.post()
                .uri("https://api.anthropic.com/v1/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() { });

        if (response == null || !(response.get("content") instanceof List<?> blocks)) {
            return null;
        }

        StringBuilder text = new StringBuilder();
        for (Object block : blocks) {
            if (block instanceof Map<?, ?> map && "text".equals(map.get("type"))
                    && map.get("text") != null) {
                text.append(map.get("text"));
            }
        }
        return text.toString();
    }

    private String buildContext(Long userId) {

        StringBuilder sb = new StringBuilder();

        if (userId == null) {
            sb.append("The visitor is not logged in (no cart or order information available).\n");
        } else {
            List<AmzCart> items = cartService.getCartItems(userId);
            sb.append("Cart (").append(items.size()).append(" product(s)):\n");
            for (AmzCart item : items) {
                sb.append("- ").append(item.getProduct().getProductName()).append(" x ")
                  .append(item.getQuantity()).append(" = ").append(money(item.getSubtotal())).append('\n');
            }
            sb.append("Cart total: ").append(money(cartService.getCartTotal(userId))).append('\n');

            sb.append("Latest orders:\n");
            orderService.getUserOrders(userId).stream().limit(5).forEach(o ->
                    sb.append("- ").append(o.getOrderNumber()).append(" status ").append(o.getStatus())
                      .append(", total ").append(money(o.getTotalAmount()))
                      .append(", payment ").append(o.getPaymentMethod()).append('/')
                      .append(o.getPaymentStatus()).append('\n'));
        }

        sb.append("Catalog:\n");
        productService.getAllProducts().stream().limit(30).forEach(p ->
                sb.append("- ").append(p.getProductName()).append(" (").append(p.getCategory())
                  .append(") ").append(money(p.getPrice())).append(", stock ")
                  .append(p.getQuantity()).append('\n'));

        return sb.toString();
    }

    // ------------------------------------------------------------------ helpers

    private ChatResponse helpReply() {
        return reply("I can help you with:\n"
                + "- your cart and cart total\n"
                + "- checkout and payment methods\n"
                + "- order status and tracking\n"
                + "- cancellation and return policy\n"
                + "- finding products (try \"show laptops under 60000\")\n"
                + "- basic troubleshooting\n"
                + "What would you like to know?",
                "Show my cart", "Track my order", "Return policy", "Find a laptop");
    }

    private ChatResponse reply(String text, String... suggestions) {
        return new ChatResponse(text, List.of(), List.of(suggestions));
    }

    private boolean containsAny(String text, String... words) {
        for (String w : words) {
            if (text.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private String money(double amount) {
        return RUPEE + String.format(Locale.US, "%,.2f", amount);
    }
}
