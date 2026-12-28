package com.restoforge.api.commandes.dto;

import com.restoforge.api.commandes.SupplierOrder;
import com.restoforge.api.commandes.SupplierOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record SupplierOrderSummaryResponse(
    Long id,
    Long supplierId,
    String supplierName,
    SupplierOrderStatus status,
    Instant createdAt,
    int lineCount,
    BigDecimal total
) {

  public static SupplierOrderSummaryResponse from(SupplierOrder order) {
    return new SupplierOrderSummaryResponse(
        order.getId(),
        order.getSupplier().getId(),
        order.getSupplier().getName(),
        order.getStatus(),
        order.getCreatedAt(),
        order.getLines().size(),
        order.getTotal());
  }
}
