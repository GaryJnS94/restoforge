package com.restoforge.api.commandes.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record SupplierOrderCreateRequest(
    @NotNull Long supplierId,
    @NotNull @Valid List<SupplierOrderLineCreateRequest> lines
) {
}
