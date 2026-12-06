
package com.tka.repository;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.tka.entity.AmzProduct;

@Repository
public interface AmzProductRepository
        extends JpaRepository<AmzProduct, Long> {

    List<AmzProduct> findByProductNameContainingIgnoreCase(String productName);

    List<AmzProduct> findByCategoryIgnoreCase(String category);

    // search by name (+ sorting)
    List<AmzProduct> findByProductNameContainingIgnoreCase(
            String productName, Sort sort);

    // search by name and filter by category (+ sorting)
    List<AmzProduct> findByProductNameContainingIgnoreCaseAndCategoryIgnoreCase(
            String productName, String category, Sort sort);

    // all distinct categories for the filter drop-down
    @Query("SELECT DISTINCT p.category FROM AmzProduct p "
            + "WHERE p.category IS NOT NULL ORDER BY p.category")
    List<String> findDistinctCategories();
}
