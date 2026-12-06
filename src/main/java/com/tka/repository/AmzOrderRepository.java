
package com.tka.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.tka.entity.AmzOrder;

@Repository
public interface AmzOrderRepository extends JpaRepository<AmzOrder, Long> {

    List<AmzOrder> findByUser_UserId(Long userId);

    // order history, newest first
    List<AmzOrder> findByUser_UserIdOrderByOrderDateDesc(Long userId);

    // admin: every order, newest first
    List<AmzOrder> findAllByOrderByOrderDateDesc();

    Optional<AmzOrder> findByOrderNumber(String orderNumber);

    boolean existsByOrderNumber(String orderNumber);
}
