package com.restoforge.api.commandes.dto;

import com.restoforge.api.commandes.SupplierOrder;
import com.restoforge.api.commandes.SupplierOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SupplierOrderResponse(
    Long id,
    Long supplierId,
    String supplierName,
    SupplierOrderStatus status,
    Instant createdAt,
    Instant sentAt,
    Instant receivedAt,
    BigDecimal total,
    List<SupplierOrderLineResponse> lines
) {

  public static SupplierOrderResponse from(SupplierOrder order) {
    return new SupplierOrderResponse(
        order.getId(),
        order.getSupplier().getId(),
        order.getSupplier().getName(),
        order.getStatus(),
        order.getCreatedAt(),
        order.getSentAt(),
        order.getReceivedAt(),
        order.getTotal(),
        order.getLines().stream()
            .map(SupplierOrderLineResponse::from)
            .toList());
  }
}