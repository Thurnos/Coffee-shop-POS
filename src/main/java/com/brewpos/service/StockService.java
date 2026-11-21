package com.brewpos.service;

import com.brewpos.domain.MenuItem;
import com.brewpos.domain.OrderLine;
import com.brewpos.repo.MenuItemRepository;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Optional stock counting. An item with a stock number is tracked: every sale takes units off, selling the
 * last one switches the item to "sold out", and voiding a sale puts the units back. Items without a stock
 * number are never touched. All methods must run inside the sale's (or void's) transaction.
 */
@Service
public class StockService {
    private final MenuItemRepository menu;

    public StockService(MenuItemRepository menu) {
        this.menu = menu;
    }

    /**
     * Takes the sold units out of stock. The caller has already locked the items (OrderService does this in
     * sorted order). Refuses the whole sale if any tracked item does not have enough left.
     *
     * @return true if any item's stock or availability changed (other screens should refresh the menu)
     */
    public boolean deduct(List<OrderLine> lines) {
        Map<Long, Integer> needed = new TreeMap<>();
        for (OrderLine l : lines) {
            if (l.getMenuItemId() != null) needed.merge(l.getMenuItemId(), l.getQuantity(), Integer::sum);
        }
        boolean changed = false;
        for (Map.Entry<Long, Integer> e : needed.entrySet()) {
            MenuItem item = menu.findById(e.getKey()).orElse(null);
            if (item == null || !item.isStockTracked()) continue;
            int left = item.getStockQuantity();
            if (left < e.getValue()) {
                throw new BusinessException(left == 0
                        ? item.getName() + " is sold out"
                        : "Only " + left + " left of " + item.getName());
            }
            item.setStockQuantity(left - e.getValue());
            if (left - e.getValue() == 0) item.setAvailable(false);
            for (OrderLine l : lines) {
                if (e.getKey().equals(l.getMenuItemId())) l.markStockDeducted();
            }
            changed = true;
        }
        return changed;
    }

    /** Puts units back after a void. Only lines that actually took stock are restored. */
    public boolean restore(List<OrderLine> lines) {
        Map<Long, Integer> back = new TreeMap<>();      // sorted ids: same lock order as a sale, so no deadlocks
        for (OrderLine l : lines) {
            if (l.isStockDeducted() && l.getMenuItemId() != null) back.merge(l.getMenuItemId(), l.getQuantity(), Integer::sum);
        }
        boolean changed = false;
        for (Map.Entry<Long, Integer> e : back.entrySet()) {
            MenuItem item = menu.lockById(e.getKey()).orElse(null);   // null: the item was deleted since
            if (item == null || !item.isStockTracked()) continue;
            int before = item.getStockQuantity();
            item.setStockQuantity(before + e.getValue());
            if (before == 0) item.setAvailable(true);
            changed = true;
        }
        return changed;
    }

    /**
     * Sets the count by hand (stocktake, delivery arrived). {@code quantity == null} stops tracking the item.
     * Reaching zero switches the item off; going from zero to something switches it back on.
     */
    @Transactional
    public MenuItem set(Long id, Integer quantity, Integer lowStockThreshold) {
        MenuItem item = menu.lockById(id).orElseThrow(() -> new NotFoundException("Menu item " + id + " not found"));
        Integer old = item.getStockQuantity();
        item.setStockQuantity(quantity);
        if (lowStockThreshold != null) item.setLowStockThreshold(lowStockThreshold);
        if (quantity != null) {
            if (quantity == 0) item.setAvailable(false);
            else if (old != null && old == 0) item.setAvailable(true);
        }
        return item;
    }
}
