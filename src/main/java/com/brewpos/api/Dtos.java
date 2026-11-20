package com.brewpos.api;

import com.brewpos.domain.Enums;
import com.brewpos.domain.Enums.OrderStatus;
import com.brewpos.domain.Enums.OrderType;
import com.brewpos.domain.Enums.PaymentMethod;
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
            @NotEmpty @Valid List<LineRequest> lines,
            @Min(0) @Max(100) Integer discountPercent,
            @DecimalMin("0") BigDecimal tipPercent,
            @DecimalMin("0") BigDecimal tipAmount,
            String customerPhone,
            @Size(max = 60) String customerName,
            boolean redeemCoupon,
            @NotNull PaymentMethod paymentMethod,
            @DecimalMin("0") BigDecimal cashReceived) {}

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

    public record CustomerRequest(@NotBlank String phone, @Size(max = 60) String name) {}

    // ---------- responses ----------

    public record OptionView(Long id, String name, BigDecimal price) {}

    public record OptionGroupView(String code, String name, List<OptionView> options) {}

    public record MenuItemView(Long id, String name, String category, BigDecimal basePrice, String emoji,
                               Station station, boolean sizeable, boolean available, String optionGroupCode) {}

    public record LineView(String name, String sizeCode, Station station, int quantity, BigDecimal unitPrice,
                           BigDecimal lineTotal, List<String> extras, String specialRequest) {}

    public record OrderView(Long number, Instant createdAt, OrderStatus status, OrderType type,
                            String tableOrName, String note, List<LineView> lines,
                            BigDecimal subtotal, int discountPercent, BigDecimal percentDiscount,
                            BigDecimal couponDiscount, BigDecimal total, BigDecimal tip, BigDecimal toPay,
                            PaymentMethod paymentMethod, BigDecimal cashReceived, BigDecimal changeGiven,
                            String customerName, Integer pointsEarned, Integer pointsBalance) {}

    public record CustomerView(String phone, String name, int points, BigDecimal totalSpent, int visits,
                               String tier, boolean canRedeemCoupon) {}

    public record TopItem(String name, long sold) {}

    public record SalesSummary(String from, String to, int orders, int voided, BigDecimal revenue,
                               BigDecimal averageOrder, BigDecimal cash, BigDecimal card,
                               BigDecimal discountsGiven, BigDecimal tips,
                               List<BigDecimal> revenueByHour, List<TopItem> bestSellers) {}

    public record ApiError(String message) {}
}
