
package com.tka.service;

import java.util.List;

import com.tka.entity.AmzProduct;

public interface AmzProductService {

    AmzProduct addProduct(AmzProduct product);

    List<AmzProduct> getAllProducts();

    /** @throws com.tka.exception.ProductNotFoundException when the product does not exist */
    AmzProduct getProductById(Long productId);

    List<AmzProduct> searchProduct(String productName);

    /**
     * Search by name, filter by category and sort by price.
     *
     * @param keyword  part of the product name (blank = all)
     * @param category category name (blank = all)
     * @param sort     "price_asc" (Low to High), "price_desc" (High to Low) or blank
     */
    List<AmzProduct> searchAndFilter(String keyword, String category, String sort);

    List<String> getCategories();

    AmzProduct updateProduct(Long productId, AmzProduct product);

    void deleteProduct(Long productId);
}
