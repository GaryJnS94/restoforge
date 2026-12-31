package com.restoforge.api.commandes.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record SupplierOrderLineCreateRequest(
    @NotNull Long productId,
    @NotNull
    @DecimalMin(value = "0.0", inclusive = false)
    @Digits(integer = 7, fraction = 3)
    BigDecimal quantity
) {
}
