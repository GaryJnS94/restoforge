package com.restoforge.api.commandes;

import static org.assertj.core.api.Assertions.assertThat;

import com.restoforge.api.TestcontainersConfiguration;
import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.supplier.Supplier;
import java.math.BigDecimal;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * Test d'intégration de SupplierOrderRepository contre un PostgreSQL réel.
 *
 * <p>
 * Aucun profil n'est actif : la base part vide, chaque test crée ses données.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class SupplierOrderRepositoryTest {

  @Autowired
  private SupplierOrderRepository supplierOrderRepository;

  @Autowired
  private TestEntityManager entityManager;

  @Test
  @DisplayName("règle 10 — findById relit le prix figé de la ligne et le nom du produit")
  void findById_prixDeLigneFigeEtProduitCharge() {
    Supplier metro = entityManager.persist(new Supplier("Metro"));
    Product beurre = entityManager.persist(new Product(
        "Beurre doux", "kg", new BigDecimal("8.40"), metro, new BigDecimal("6")));
    SupplierOrder order = entityManager.persist(new SupplierOrder(metro));
    entityManager.persist(new SupplierOrderLine(
        order, beurre, new BigDecimal("9.500"), new BigDecimal("8.40")));

    beurre.setUnitPrice(new BigDecimal("9.00"));
    entityManager.flush();
    entityManager.clear();

    SupplierOrder relu = supplierOrderRepository.findById(order.getId()).orElseThrow();

    // Avant toute lecture : sinon Hibernate chargerait la relation en LAZY
    // (la session du @DataJpaTest reste ouverte) et le test passerait sans EntityGraph.
    assertThat(Hibernate.isInitialized(relu.getSupplier())).isTrue();
    assertThat(Hibernate.isInitialized(relu.getLines())).isTrue();
    SupplierOrderLine ligne = relu.getLines().getFirst();
    assertThat(Hibernate.isInitialized(ligne.getProduct())).isTrue();

    assertThat(relu.getSupplier().getName()).isEqualTo("Metro");
    assertThat(relu.getLines()).hasSize(1);
    assertThat(ligne.getUnitPrice()).isEqualByComparingTo("8.40");
    assertThat(ligne.getProduct().getName()).isEqualTo("Beurre doux");
  }
}
