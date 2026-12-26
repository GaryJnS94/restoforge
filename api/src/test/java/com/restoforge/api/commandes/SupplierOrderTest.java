package com.restoforge.api.commandes;

import static org.assertj.core.api.Assertions.assertThat;

import com.restoforge.api.stock.supplier.Supplier;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class SupplierOrderTest {

  @Test
  void lineTotal_arronditAuCentimeHalfUp() {
    SupplierOrderLine line = new SupplierOrderLine(
        null, null, new BigDecimal("1.5"), new BigDecimal("0.95"));

    assertThat(line.getLineTotal()).isEqualByComparingTo("1.43");
  }

  @Test
  void total_commandeSansLigne_vautZero() {
    SupplierOrder order = new SupplierOrder(
        new Supplier("Metro"), SupplierOrderStatus.DRAFT,
        null, null, null);

    assertThat(order.getTotal()).isEqualByComparingTo("0");
  }
}
