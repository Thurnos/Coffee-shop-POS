package com.brewpos.api;

import com.brewpos.api.Dtos.*;
import com.brewpos.domain.Enums;
import com.brewpos.domain.MenuItem;
import com.brewpos.domain.OptionGroup;
import com.brewpos.repo.MenuItemRepository;
import com.brewpos.repo.OptionGroupRepository;
import com.brewpos.service.BusinessException;
import com.brewpos.service.EventBroadcaster;
import com.brewpos.service.StockService;
import com.brewpos.service.NotFoundException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/menu")
@Transactional
public class MenuController {
    private final MenuItemRepository items;
    private final OptionGroupRepository groups;
    private final StockService stock;
    private final EventBroadcaster events;

    public MenuController(MenuItemRepository items, OptionGroupRepository groups, StockService stock,
                          EventBroadcaster events) {
        this.items = items;
        this.groups = groups;
        this.stock = stock;
        this.events = events;
    }

    /** Tells every open screen to reload the menu (prices, sold-out switches and stock counts changed). */
    private void menuChanged() { events.publishAfterCommit("menu", "changed"); }

    @GetMapping
    public List<MenuItemView> list() {
        return items.findAll().stream().map(Views::of).toList();
    }

    /** Cup sizes and their price changes, so the screens do not hard-code them. */
    @GetMapping("/sizes")
    public List<SizeView> sizes() {
        return java.util.Arrays.stream(Enums.Size.values())
                .map(s -> new SizeView(s.name(), s.code, s.volume, s.priceDelta)).toList();
    }

    @GetMapping("/option-groups")
    public List<OptionGroupView> optionGroups() {
        return groups.findAll().stream().map(Views::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MenuItemView create(@Valid @RequestBody MenuItemRequest r) {
        MenuItem m = new MenuItem(r.name().trim(), r.category().trim(), r.basePrice().toPlainString(),
                r.emoji(), r.station(), r.sizeable(), group(r.optionGroupCode()));
        if (r.available() != null) m.setAvailable(r.available());
        MenuItemView view = Views.of(items.save(m));
        menuChanged();
        return view;
    }

    @PutMapping("/{id}")
    public MenuItemView update(@PathVariable Long id, @Valid @RequestBody MenuItemRequest r) {
        MenuItem m = find(id);
        m.setName(r.name().trim());
        m.setCategory(r.category().trim());
        m.setBasePrice(r.basePrice());
        m.setEmoji(r.emoji());
        m.setStation(r.station());
        m.setSizeable(r.sizeable());
        m.setOptionGroup(group(r.optionGroupCode()));
        if (r.available() != null) m.setAvailable(r.available());
        menuChanged();
        return Views.of(m);   // stock fields are NOT touched here: use PATCH /{id}/stock
    }

    /** The "86 it" button: mark an item sold out or back on sale. */
    @PatchMapping("/{id}/availability")
    public MenuItemView availability(@PathVariable Long id, @RequestBody AvailabilityRequest r) {
        MenuItem m = find(id);
        m.setAvailable(r.available());
        menuChanged();
        return Views.of(m);
    }

    /** Set the stock count by hand (stocktake or delivery). quantity null stops tracking. */
    @PatchMapping("/{id}/stock")
    public MenuItemView setStock(@PathVariable Long id, @Valid @RequestBody StockRequest r) {
        MenuItemView view = Views.of(stock.set(id, r.quantity(), r.lowStockThreshold()));
        menuChanged();
        return view;
    }

    /** Tracked items that are at or below their warning level (including sold-out ones). */
    @GetMapping("/low-stock")
    public List<MenuItemView> lowStock() {
        return items.findLowOnStock().stream().map(Views::of).toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        items.delete(find(id));   // old orders keep their own copy of name and price
        menuChanged();
    }

    private MenuItem find(Long id) {
        return items.findById(id).orElseThrow(() -> new NotFoundException("Menu item " + id + " not found"));
    }

    private OptionGroup group(String code) {
        if (code == null || code.isBlank()) return null;
        return groups.findByCode(code).orElseThrow(() -> new BusinessException("Unknown option group: " + code));
    }
}
