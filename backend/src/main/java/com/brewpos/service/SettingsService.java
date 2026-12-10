package com.brewpos.service;

import com.brewpos.api.Dtos.SettingsRequest;
import com.brewpos.domain.ShopSettings;
import com.brewpos.repo.ShopSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The shop's name, address, VAT details and receipt footer. */
@Service
public class SettingsService {
    private final ShopSettingsRepository repo;

    public SettingsService(ShopSettingsRepository repo) {
        this.repo = repo;
    }

    /** Never null: if the row is somehow missing, the defaults are created. */
    @Transactional
    public ShopSettings get() {
        return repo.findById(ShopSettings.ID).orElseGet(() -> repo.save(ShopSettings.defaults()));
    }

    @Transactional
    public ShopSettings update(SettingsRequest r) {
        ShopSettings s = get();
        s.update(r.shopName().trim(), clean(r.address()), clean(r.phone()), clean(r.vatNumber()),
                r.vatRate(), r.receiptFooter() == null ? "" : r.receiptFooter().trim());
        return s;
    }

    private static String clean(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
