package com.restoforge.api.stock.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ProductStockRequest(
    @NotNull @DecimalMin(value = "0.0", inclusive = true)
    @Digits(integer = 7, fraction = 3) BigDecimal stock
) {
}