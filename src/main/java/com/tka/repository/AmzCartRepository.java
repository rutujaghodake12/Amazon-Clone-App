
package com.tka.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.tka.entity.AmzCart;

@Repository
public interface AmzCartRepository extends JpaRepository<AmzCart, Long> {

    List<AmzCart> findByUser_UserId(Long userId);

    long countByUser_UserId(Long userId);

    void deleteByUser_UserIdAndProduct_ProductId(
            Long userId, Long productId);

    java.util.Optional<AmzCart>
        findByUser_UserIdAndProduct_ProductId(
            Long userId, Long productId);
}
