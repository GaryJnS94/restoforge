package com.restoforge.api.stock.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.restoforge.api.stock.supplier.Supplier;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Règles 2, 6 et 14 — sous le seuil et quantité suggérée. */
class ProductTest {

  @Test
  @DisplayName("stock strictement inférieur au seuil → belowThreshold")
  void isBelowThreshold_quandStockInferieurAuSeuil() {
    Product product = new Product(
        "Farine", "kg", new BigDecimal("1"), new Supplier("Metro"), new BigDecimal("10"));
    product.replaceStock(new BigDecimal("9.999"));

    assertThat(product.isBelowThreshold()).isTrue();
  }

  @Test
  @DisplayName("stock égal au seuil → pas belowThreshold")
  void isBelowThreshold_quandStockEgalAuSeuil() {
    Product product = new Product(
        "Farine", "kg", new BigDecimal("1"), new Supplier("Metro"), new BigDecimal("10"));
    product.replaceStock(new BigDecimal("10"));

    assertThat(product.isBelowThreshold()).isFalse();
  }

  @Test
  @DisplayName("règle 2 — sous le seuil, suggestedQuantity = 2 × seuil − stock")
  void suggestedQuantity_quandSousLeSeuil() {
    Product beurre = new Product(
        "Beurre doux", "kg", new BigDecimal("8.40"), new Supplier("Metro"), new BigDecimal("6"));
    beurre.replaceStock(new BigDecimal("2.5"));

    assertThat(beurre.suggestedQuantity()).isEqualByComparingTo("9.5");
  }

  @Test
  @DisplayName("règle 6 — stock égal au seuil → pas de suggestion")
  void suggestedQuantity_quandStockEgalAuSeuil() {
    Product product = new Product(
        "Farine", "kg", new BigDecimal("1"), new Supplier("Metro"), new BigDecimal("10"));
    product.replaceStock(new BigDecimal("10"));

    assertThat(product.suggestedQuantity()).isNull();
  }

  @Test
  @DisplayName("règle 6 — au-dessus du seuil → pas de suggestion même si 2 × seuil − stock > 0")
  void suggestedQuantity_quandAuDessusDuSeuil() {
    Product huile = new Product(
        "Huile de tournesol", "L", new BigDecimal("2.10"), new Supplier("Metro"), new BigDecimal("10"));
    huile.replaceStock(new BigDecimal("15"));

    assertThat(huile.suggestedQuantity()).isNull();
  }
}