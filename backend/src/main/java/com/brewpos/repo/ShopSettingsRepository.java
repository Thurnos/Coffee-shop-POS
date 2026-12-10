package com.brewpos.repo;

import com.brewpos.domain.ShopSettings;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ShopSettingsRepository extends JpaRepository<ShopSettings, Long> {
    /**
     * Locks the single settings row until the transaction ends. Used as a cheap "one at a time" gate,
     * so two people cannot open (or close) a shift in the same instant.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ShopSettings s where s.id = 1")
    ShopSettings lockRow();
}
