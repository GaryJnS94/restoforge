package com.restoforge.api.commandes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.supplier.Supplier;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SupplierOrderTest {

  @Test
  void lineTotal_arronditAuCentimeHalfUp() {
    SupplierOrderLine line = new SupplierOrderLine(
        null, null, new BigDecimal("1.5"), new BigDecimal("0.95"));

    assertThat(line.getLineTotal()).isEqualByComparingTo("1.43");
  }

  @Test
  void total_commandeSansLigne_vautZero() {
    SupplierOrder order = new SupplierOrder(new Supplier("Metro"));

    assertThat(order.getTotal()).isEqualByComparingTo("0");
  }

  @Test
  @DisplayName("règles 3 et 8 — markSent passe en SENT et renseigne sentAt")
  void markSent_brouillonAvecLigne() {
    SupplierOrder order = draftWithLine();

    order.markSent();

    assertThat(order.getStatus()).isEqualTo(SupplierOrderStatus.SENT);
    assertThat(order.getSentAt()).isNotNull();
    assertThat(order.getReceivedAt()).isNull();
  }

  @Test
  @DisplayName("règle 3 — markSent refuse une commande déjà envoyée")
  void markSent_dejaEnvoyee() {
    SupplierOrder order = draftWithLine();
    order.markSent();

    assertThatThrownBy(order::markSent)
        .isInstanceOf(InvalidSupplierOrderStatusTransitionException.class)
        .hasMessageContaining("already SENT");
  }

  @Test
  @DisplayName("règle 19 — markSent refuse un brouillon sans ligne")
  void markSent_sansLigne() {
    SupplierOrder order = new SupplierOrder(new Supplier("Metro"));
    ReflectionTestUtils.setField(order, "id", 3L);

    assertThatThrownBy(order::markSent)
        .isInstanceOf(EmptySupplierOrderException.class)
        .hasMessageContaining("no lines");
    assertThat(order.getStatus()).isEqualTo(SupplierOrderStatus.DRAFT);
    assertThat(order.getSentAt()).isNull();
  }

  private static SupplierOrder draftWithLine() {
    Supplier metro = new Supplier("Metro");
    Product beurre = new Product(
        "Beurre doux", "kg", new BigDecimal("8.40"), metro, new BigDecimal("6"));
    SupplierOrder order = new SupplierOrder(metro);
    order.getLines().add(new SupplierOrderLine(
        order, beurre, new BigDecimal("9.500"), new BigDecimal("8.40")));
    ReflectionTestUtils.setField(order, "id", 1L);
    return order;
  }
}
