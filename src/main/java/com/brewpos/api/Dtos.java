package com.brewpos.api;

import com.brewpos.domain.Enums;
import com.brewpos.domain.Enums.OrderStatus;
import com.brewpos.domain.Enums.OrderType;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.domain.Enums.PrintStatus;
import com.brewpos.domain.Enums.PrintTarget;
import com.brewpos.domain.Enums.Role;
import com.brewpos.domain.Enums.Station;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Request and response shapes for the REST API. */
public final class Dtos {
    private Dtos() {}

    // ---------- requests ----------

    public record LineRequest(
            @NotNull Long menuItemId,
            Enums.Size size,                 // null = MEDIUM for sizeable items
            List<Long> optionIds,
            @Size(max = 80) String specialRequest,
            @Min(1) @Max(50) int quantity) {}

    public record CreateOrderRequest(
            @NotNull OrderType type,
            @Size(max = 40) String tableOrName,
            @Size(max = 200) String note,
            @NotEmpty @jakarta.validation.constraints.Size(max = 60) @Valid List<LineRequest> lines,
            @Min(0) @Max(100) Integer discountPercent,
            @DecimalMin("0") BigDecimal tipPercent,
            @DecimalMin("0") BigDecimal tipAmount,
            String customerPhone,
            @Size(max = 60) String customerName,
            boolean redeemCoupon,
            @NotNull PaymentMethod paymentMethod,
            @DecimalMin("0") BigDecimal cashReceived,
            Boolean printReceipt,            // null = true
            Boolean printTickets) {}         // null = true

    public record LoginResponse(String username, String displayName, Role role, boolean mustChangePassword) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 72) String newPassword) {}

    public record CreateStaffRequest(@NotBlank @Size(min = 3, max = 30) @Pattern(regexp = "[A-Za-z0-9._-]+") String username,
                                     @NotBlank @Size(max = 60) String displayName,
                                     @NotNull Role role,
                                     @NotBlank @Size(min = 8, max = 72) String password) {}

    public record UpdateStaffRequest(@NotBlank @Size(max = 60) String displayName, @NotNull Role role, boolean active) {}

    public record ResetPasswordRequest(@NotBlank @Size(min = 8, max = 72) String newPassword) {}

    public record ConfigView(String shopName, int pointsPerCoupon, BigDecimal couponValue, boolean shiftsRequired) {}

    public record SizeView(String name, String code, String volume, BigDecimal priceDelta) {}

    public record StaffView(Long id, String username, String displayName, Role role, boolean active) {}

    public record PrintJobView(Long id, Long orderId, PrintTarget target, PrintStatus status, int attempts,
                               String lastError, Instant createdAt) {}

    public record PrinterView(PrintTarget target, String driver) {}

    public record MenuItemRequest(
            @NotBlank String name,
            @NotBlank String category,
            @NotNull @DecimalMin("0") BigDecimal basePrice,
            String emoji,
            @NotNull Station station,
            boolean sizeable,
            String optionGroupCode,
            Boolean available) {}

    public record AvailabilityRequest(boolean available) {}

    /** quantity null = stop tracking stock for this item. */
    public record StockRequest(@Min(0) @Max(100000) Integer quantity,
                               @Min(0) @Max(100000) Integer lowStockThreshold) {}

    public record SettingsRequest(@NotBlank @Size(max = 100) String shopName,
                                  @Size(max = 200) String address,
                                  @Size(max = 40) String phone,
                                  @Size(max = 40) String vatNumber,
                                  @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal vatRate,
                                  @Size(max = 200) String receiptFooter) {}

    public record OpenShiftRequest(@NotNull @DecimalMin("0") @DecimalMax("100000") BigDecimal openingFloat) {}

    public record CloseShiftRequest(@NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal countedCash,
                                    @Size(max = 200) String note) {}

    public record CustomerRequest(@NotBlank String phone, @Size(max = 60) String name) {}

    // ---------- responses ----------

    public record OptionView(Long id, String name, BigDecimal price) {}

    public record OptionGroupView(String code, String name, List<OptionView> options) {}

    public record MenuItemView(Long id, String name, String category, BigDecimal basePrice, String emoji,
                               Station station, boolean sizeable, boolean available, String optionGroupCode,
                               Integer stockQuantity, int lowStockThreshold) {}

    public record SettingsView(String shopName, String address, String phone, String vatNumber,
                               BigDecimal vatRate, String receiptFooter) {}

    /** expectedCash, cashSales and variance are null for cashiers (they count the drawer blind). */
    public record ShiftView(Long id, Instant openedAt, String openedBy, BigDecimal openingFloat, Instant closedAt,
                            String closedBy, BigDecimal cashSales, BigDecimal expectedCash,
                            BigDecimal countedCash, BigDecimal variance, String note) {}

    public record LineView(String name, String sizeCode, Station station, int quantity, BigDecimal unitPrice,
                           BigDecimal lineTotal, List<String> extras, String specialRequest) {}

    public record OrderView(Long number, Instant createdAt, OrderStatus status, OrderType type,
                            String tableOrName, String note, List<LineView> lines,
                            BigDecimal subtotal, int discountPercent, BigDecimal percentDiscount,
                            BigDecimal couponDiscount, BigDecimal total, BigDecimal tip, BigDecimal toPay,
                            PaymentMethod paymentMethod, BigDecimal cashReceived, BigDecimal changeGiven,
                            String customerName, Integer pointsEarned, Integer pointsBalance,
                            String createdBy, String voidedBy) {}

    public record CustomerView(String phone, String name, int points, BigDecimal totalSpent, int visits,
                               String tier, boolean canRedeemCoupon) {}

    public record TopItem(String name, long sold) {}

    public record SalesSummary(String from, String to, int orders, int voided, BigDecimal revenue,
                               BigDecimal averageOrder, BigDecimal cash, BigDecimal card,
                               BigDecimal discountsGiven, BigDecimal tips, BigDecimal vat,
                               List<BigDecimal> revenueByHour, List<TopItem> bestSellers) {}

    /** code is a machine-readable reason for the few cases the screen must react to (e.g. PASSWORD_CHANGE_REQUIRED). */
    public record ApiError(String message, String code) {
        public ApiError(String message) { this(message, null); }
    }
}
