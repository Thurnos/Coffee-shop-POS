package com.brewpos.service;

import com.brewpos.domain.CustomerOrder;
import com.brewpos.domain.Enums.OrderType;
import com.brewpos.domain.Enums.Station;
import com.brewpos.domain.OrderLine;
import com.brewpos.domain.ShopSettings;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Builds plain-text receipts and separate barista/kitchen tickets.
 * Output is fixed-width text sized for an 80 mm thermal printer (42 columns),
 * ready to be wrapped in ESC/POS commands by a printer service later.
 */
@Service
public class TicketService {
    private final SettingsService settings;
    private final ZoneId zone;
    private final int width;

    public TicketService(SettingsService settings,
                         @Value("${brew.timezone:Europe/Sofia}") String zone,
                         @Value("${brew.printing.width:42}") int width) {
        this.settings = settings;
        this.zone = ZoneId.of(zone);
        this.width = width;
    }

    public record Ticket(Station station, String text) {}

    /** One ticket per station that has items. Never includes prices. */
    public List<Ticket> stationTickets(CustomerOrder o) {
        Map<Station, List<OrderLine>> byStation = new EnumMap<>(Station.class);
        for (OrderLine l : o.getLines()) byStation.computeIfAbsent(l.getStation(), s -> new ArrayList<>()).add(l);

        List<Ticket> out = new ArrayList<>();
        byStation.forEach((station, lines) -> {
            StringBuilder sb = new StringBuilder();
            sb.append(center(station.name())).append('\n');
            String where = o.getType() == OrderType.TAKEAWAY
                    ? "TAKEAWAY " + nz(o.getTableOrName()) : "TABLE " + dash(o.getTableOrName());
            sb.append(center("#" + o.getId() + "  " + where.trim())).append('\n');
            sb.append(center(time(o))).append('\n');
            sb.append(line('=')).append('\n');
            for (OrderLine l : lines) {
                sb.append(l.getQuantity()).append("x ").append(l.displayName()).append('\n');
                for (String e : l.getExtras()) sb.append("   + ").append(e).append('\n');
                if (l.getSpecialRequest() != null) sb.append("   ! ").append(l.getSpecialRequest()).append('\n');
            }
            if (o.getNote() != null) sb.append(line('-')).append("\nNOTE: ").append(o.getNote()).append('\n');
            out.add(new Ticket(station, sb.toString()));
        });
        return out;
    }

    public String receipt(CustomerOrder o) {
        ShopSettings shop = settings.get();
        StringBuilder sb = new StringBuilder();
        sb.append(center(shop.getShopName())).append('\n');
        if (filled(shop.getAddress())) sb.append(center(shop.getAddress())).append('\n');
        if (filled(shop.getPhone())) sb.append(center("Tel " + shop.getPhone())).append('\n');
        if (filled(shop.getVatNumber())) sb.append(center("VAT no. " + shop.getVatNumber())).append('\n');
        sb.append(center("Receipt #" + o.getId())).append('\n');
        sb.append(center(o.getCreatedAt().atZone(zone)
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))).append('\n');
        sb.append(line('-')).append('\n');
        for (OrderLine l : o.getLines()) {
            sb.append(row(l.getQuantity() + "x " + l.displayName(), eur(l.lineTotal()))).append('\n');
            for (String e : l.getExtras()) sb.append("   + ").append(e).append('\n');
            if (l.getSpecialRequest() != null) sb.append("   ! ").append(l.getSpecialRequest()).append('\n');
        }
        sb.append(line('-')).append('\n');
        if (o.getPercentDiscount().signum() > 0 || o.getCouponDiscount().signum() > 0) {
            sb.append(row("Subtotal", eur(o.getSubtotal()))).append('\n');
        }
        if (o.getPercentDiscount().signum() > 0) {
            sb.append(row("Discount " + o.getDiscountPercent() + "%", "-" + eur(o.getPercentDiscount()))).append('\n');
        }
        if (o.getCouponDiscount().signum() > 0) {
            sb.append(row("Loyalty coupon", "-" + eur(o.getCouponDiscount()))).append('\n');
        }
        sb.append(row("TOTAL", eur(o.getTotal()))).append('\n');
        if (o.getVatAmount().signum() > 0) {
            sb.append(row("  incl. VAT " + o.getVatRate().stripTrailingZeros().toPlainString() + "%",
                    eur(o.getVatAmount()))).append('\n');
        }
        if (o.getTip().signum() > 0) {
            sb.append(row("Tip", eur(o.getTip()))).append('\n');
            sb.append(row("TO PAY", eur(o.getTotal().add(o.getTip())))).append('\n');
        }
        sb.append("Paid: ").append(o.getPaymentMethod()).append('\n');
        if (o.getCashReceived() != null) {
            sb.append(row("Received", eur(o.getCashReceived()))).append('\n');
            sb.append(row("Change", eur(o.getChangeGiven()))).append('\n');
        }
        if (o.getCustomer() != null) {
            sb.append(line('-')).append('\n');
            sb.append(o.getCustomer().getName()).append(": +").append(o.getPointsEarned())
                    .append(" pts (balance ").append(o.getCustomer().getPoints()).append(")\n");
        }
        sb.append(line('-')).append('\n');
        if (filled(shop.getReceiptFooter())) sb.append(center(shop.getReceiptFooter())).append('\n');
        return sb.toString();
    }

    // ---------- text helpers ----------

    private String time(CustomerOrder o) {
        return o.getCreatedAt().atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    private static String eur(BigDecimal v) { return "EUR " + v.setScale(2, java.math.RoundingMode.HALF_UP); }
    private static boolean filled(String s) { return s != null && !s.isBlank(); }
    private static String nz(String s) { return s == null ? "" : s; }
    private static String dash(String s) { return s == null || s.isBlank() ? "-" : s; }
    private String line(char c) { return String.valueOf(c).repeat(width); }

    private String center(String s) {
        if (s.length() >= width) return s;
        return " ".repeat((width - s.length()) / 2) + s;
    }

    private String row(String left, String right) {
        int gap = Math.max(1, width - left.length() - right.length());
        return left + " ".repeat(gap) + right;
    }
}
