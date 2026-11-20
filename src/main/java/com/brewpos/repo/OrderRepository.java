package com.brewpos.repo;

import com.brewpos.domain.CustomerOrder;
import com.brewpos.domain.Enums.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findByStatusInOrderByCreatedAtAsc(Collection<OrderStatus> statuses);

    List<CustomerOrder> findByCreatedAtBetweenOrderByCreatedAtDesc(Instant from, Instant to);
}
