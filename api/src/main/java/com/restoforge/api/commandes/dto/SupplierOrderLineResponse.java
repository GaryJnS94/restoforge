package com.restoforge.api.commandes.dto;

import com.restoforge.api.commandes.SupplierOrderLine;
import java.math.BigDecimal;

public record SupplierOrderLineResponse(
    Long id,
    Long productId,
    String productName,
    String unit,
    BigDecimal quantity,
    BigDecimal unitPrice,
    BigDecimal lineTotal
) {

  public static SupplierOrderLineResponse from(SupplierOrderLine line) {
    return new SupplierOrderLineResponse(
        line.getId(),
        line.getProduct().getId(),
        line.getProduct().getName(),
        line.getProduct().getUnit(),
        line.getQuantity(),
        line.getUnitPrice(),
        line.getLineTotal());
  }
}