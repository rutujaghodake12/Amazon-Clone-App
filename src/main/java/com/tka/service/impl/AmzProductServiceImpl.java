
package com.tka.service.impl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.tka.entity.AmzProduct;
import com.tka.exception.InvalidQuantityException;
import com.tka.exception.ProductNotFoundException;
import com.tka.repository.AmzProductRepository;
import com.tka.service.AmzProductService;

@Service
public class AmzProductServiceImpl implements AmzProductService {

    private static final Logger log = LoggerFactory.getLogger(AmzProductServiceImpl.class);

    private final AmzProductRepository productRepository;

    public AmzProductServiceImpl(AmzProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public AmzProduct addProduct(AmzProduct product) {
        validate(product);
        AmzProduct saved = productRepository.save(product);
        log.info("Product added: id={}, name={}", saved.getProductId(), saved.getProductName());
        return saved;
    }

    @Override
    public List<AmzProduct> getAllProducts() {
        return productRepository.findAll();
    }

    @Override
    public AmzProduct getProductById(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(
                        "Product not found with id " + productId));
    }

    @Override
    public List<AmzProduct> searchProduct(String productName) {
        return productRepository
                .findByProductNameContainingIgnoreCase(productName);
    }

    @Override
    public List<AmzProduct> searchAndFilter(String keyword, String category, String sort) {

        String name = keyword == null ? "" : keyword.trim();
        boolean hasCategory = category != null && !category.trim().isEmpty();

        Sort order;
        if ("price_asc".equals(sort)) {
            order = Sort.by(Sort.Direction.ASC, "price");        // Low to High
        } else if ("price_desc".equals(sort)) {
            order = Sort.by(Sort.Direction.DESC, "price");       // High to Low
        } else {
            order = Sort.by(Sort.Direction.ASC, "productId");
        }

        List<AmzProduct> result = hasCategory
                ? productRepository
                        .findByProductNameContainingIgnoreCaseAndCategoryIgnoreCase(
                                name, category.trim(), order)
                : productRepository.findByProductNameContainingIgnoreCase(name, order);

        log.debug("Product search keyword='{}', category='{}', sort='{}' -> {} result(s)",
                name, category, sort, result.size());
        return result;
    }

    @Override
    public List<String> getCategories() {
        return productRepository.findDistinctCategories();
    }

    @Override
    public AmzProduct updateProduct(Long productId, AmzProduct product) {
        validate(product);

        AmzProduct existing = getProductById(productId);

        existing.setProductName(product.getProductName());
        existing.setDescription(product.getDescription());
        existing.setPrice(product.getPrice());
        existing.setQuantity(product.getQuantity());
        existing.setCategory(product.getCategory());
        existing.setImageUrl(product.getImageUrl());

        log.info("Product updated: id={}", productId);
        return productRepository.save(existing);
    }

    @Override
    public void deleteProduct(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new ProductNotFoundException("Product not found with id " + productId);
        }

        productRepository.deleteById(productId);
        log.info("Product deleted: id={}", productId);
    }

    private void validate(AmzProduct product) {
        if (product.getProductName() == null || product.getProductName().trim().isEmpty()) {
            throw new IllegalArgumentException("Product name is required");
        }
        if (product.getPrice() < 0) {
            throw new IllegalArgumentException("Price cannot be negative");
        }
        if (product.getQuantity() < 0) {
            throw new InvalidQuantityException("Stock quantity cannot be negative");
        }
    }
}
