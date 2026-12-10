package com.brewpos.api;

import com.brewpos.api.Dtos.SettingsRequest;
import com.brewpos.api.Dtos.SettingsView;
import com.brewpos.domain.ShopSettings;
import com.brewpos.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Owner-only: the shop details printed on receipts. */
@RestController
@RequestMapping("/api/settings")
@Transactional
public class SettingsController {
    private final SettingsService settings;

    public SettingsController(SettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    public SettingsView get() {
        return view(settings.get());
    }

    @PutMapping
    public SettingsView update(@Valid @RequestBody SettingsRequest r) {
        return view(settings.update(r));
    }

    private static SettingsView view(ShopSettings s) {
        return new SettingsView(s.getShopName(), s.getAddress(), s.getPhone(), s.getVatNumber(),
                s.getVatRate(), s.getReceiptFooter());
    }
}
