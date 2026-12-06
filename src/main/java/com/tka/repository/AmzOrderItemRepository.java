
package com.tka.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.tka.entity.AmzOrderItem;

@Repository
public interface AmzOrderItemRepository extends JpaRepository<AmzOrderItem, Long> {

    List<AmzOrderItem> findByOrder_OrderId(Long orderId);
}
