package com.restoforge.api.commandes.dto;

import jakarta.validation.constraints.NotBlank;

public record SupplierOrderStatusRequest(
    @NotBlank String status
) {
}
