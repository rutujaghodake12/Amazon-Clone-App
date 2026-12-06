
package com.tka.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tka.entity.AmzProduct;
import com.tka.exception.AmzException;
import com.tka.service.AmzProductService;
import com.tka.util.SessionUtil;

import jakarta.servlet.http.HttpSession;

@Controller
public class AmzProductController {

    private static final Logger log = LoggerFactory.getLogger(AmzProductController.class);

    private final AmzProductService productService;

    public AmzProductController(AmzProductService productService) {
        this.productService = productService;
    }

    /**
     * Product list with search (by name), category filter and price sorting.
     * When called with ajax=true only the product grid fragment is returned,
     * so the page can refresh the products dynamically without reloading.
     */
    @GetMapping("/products")
    public String getAllProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false, defaultValue = "false") boolean ajax,
            Model model) {

        model.addAttribute("products",
                productService.searchAndFilter(keyword, category, sort));

        if (ajax) {
            return "fragments/product-grid";
        }

        model.addAttribute("categories", productService.getCategories());
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("selectedSort", sort);

        return "products";
    }

    // Search products (old URL kept, now handled by /products)
    @GetMapping("/search-product")
    public String searchProduct(
            @RequestParam String productName,
            RedirectAttributes redirectAttributes) {

        redirectAttributes.addAttribute("keyword", productName);
        return "redirect:/products";
    }

    // View product details
    @GetMapping("/product/{id}")
    public String getProduct(
            @PathVariable Long id,
            Model model) {

        model.addAttribute("product", productService.getProductById(id));
        return "product-details";
    }

    // ------------------------------------------------------------- admin

    // Admin: Add product page
    @GetMapping("/admin/add-product")
    public String addProductPage(HttpSession session) {

        if (!SessionUtil.isAdmin(session)) {
            return "redirect:/login";
        }

        return "add-product";
    }

    // Admin: Save product
    @PostMapping("/admin/add-product")
    public String addProduct(
            @ModelAttribute AmzProduct product,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (!SessionUtil.isAdmin(session)) {
            return "redirect:/login";
        }

        try {
            productService.addProduct(product);
            redirectAttributes.addFlashAttribute("success", "Product added successfully");
            return "redirect:/admin";

        } catch (IllegalArgumentException | AmzException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("product", product);
            return "add-product";
        }
    }

    // Admin: Edit product page (re-uses add-product.jsp)
    @GetMapping("/admin/edit-product/{id}")
    public String editProductPage(
            @PathVariable Long id,
            HttpSession session,
            Model model) {

        if (!SessionUtil.isAdmin(session)) {
            return "redirect:/login";
        }

        model.addAttribute("product", productService.getProductById(id));
        model.addAttribute("editMode", true);
        return "add-product";
    }

    // Admin: Update product
    @PostMapping("/admin/edit-product/{id}")
    public String editProduct(
            @PathVariable Long id,
            @ModelAttribute AmzProduct product,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (!SessionUtil.isAdmin(session)) {
            return "redirect:/login";
        }

        try {
            productService.updateProduct(id, product);
            redirectAttributes.addFlashAttribute("success", "Product updated successfully");
            return "redirect:/admin";

        } catch (IllegalArgumentException | AmzException e) {
            product.setProductId(id);
            model.addAttribute("error", e.getMessage());
            model.addAttribute("product", product);
            model.addAttribute("editMode", true);
            return "add-product";
        }
    }

    // Admin: Delete product (POST - a delete must never be a plain link)
    @PostMapping("/admin/delete-product/{id}")
    public String deleteProduct(
            @PathVariable Long id,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!SessionUtil.isAdmin(session)) {
            return "redirect:/login";
        }

        try {
            productService.deleteProduct(id);
            redirectAttributes.addFlashAttribute("success", "Product deleted");

        } catch (AmzException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());

        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            log.warn("Product {} cannot be deleted, it is used in carts/orders", id);
            redirectAttributes.addFlashAttribute("error",
                    "This product is part of existing carts or orders and cannot be deleted. "
                            + "Set its stock to 0 instead.");
        }

        return "redirect:/admin";
    }
}
