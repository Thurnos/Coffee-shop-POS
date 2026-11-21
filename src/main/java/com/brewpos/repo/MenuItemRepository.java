package com.brewpos.repo;

import com.brewpos.domain.MenuItem;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {
    /** Loads an item and locks its row, so two simultaneous sales cannot both take the last unit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MenuItem m where m.id = :id")
    Optional<MenuItem> lockById(@Param("id") Long id);

    /** Tracked items at or below their warning level. */
    @Query("select m from MenuItem m where m.stockQuantity is not null and m.stockQuantity <= m.lowStockThreshold order by m.stockQuantity, m.name")
    List<MenuItem> findLowOnStock();
}
