package com.restoforge.api.commandes;

import static org.assertj.core.api.Assertions.assertThat;

import com.restoforge.api.TestcontainersConfiguration;
import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.supplier.Supplier;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.util.ReflectionTestUtils;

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

  @Test
  @DisplayName("liste : plus récente d'abord, même date → plus grand id, lignes et fournisseur chargés")
  void findAllByOrderByCreatedAtDescIdDesc_triGrapheEtCommandeVide() {
    Supplier metro = entityManager.persist(new Supplier("Metro"));
    Product beurre = entityManager.persist(new Product(
        "Beurre doux", "kg", new BigDecimal("8.40"), metro, new BigDecimal("6")));

    SupplierOrder ancienne1 = entityManager.persist(new SupplierOrder(metro));
    SupplierOrder ancienne2 = entityManager.persist(new SupplierOrder(metro));
    SupplierOrder recente = entityManager.persist(new SupplierOrder(metro));
    entityManager.persist(new SupplierOrderLine(
        recente, beurre, new BigDecimal("9.500"), new BigDecimal("8.40")));

    Instant memeInstant = Instant.parse("2026-03-01T10:00:00Z");
    Instant plusRecent = Instant.parse("2026-03-02T10:00:00Z");
    ReflectionTestUtils.setField(ancienne1, "createdAt", memeInstant);
    ReflectionTestUtils.setField(ancienne2, "createdAt", memeInstant);
    ReflectionTestUtils.setField(recente, "createdAt", plusRecent);

    entityManager.flush();
    entityManager.clear();

    List<SupplierOrder> commandes =
        supplierOrderRepository.findAllByOrderByCreatedAtDescIdDesc();

    assertThat(commandes)
        .extracting(SupplierOrder::getId)
        .containsExactly(recente.getId(), ancienne2.getId(), ancienne1.getId());

    for (SupplierOrder commande : commandes) {
      // Avant toute lecture : sinon Hibernate chargerait la relation en LAZY
      // (la session du @DataJpaTest reste ouverte) et le test passerait sans EntityGraph.
      assertThat(Hibernate.isInitialized(commande.getSupplier())).isTrue();
      assertThat(Hibernate.isInitialized(commande.getLines())).isTrue();
      assertThat(commande.getSupplier().getName()).isEqualTo("Metro");
    }

    assertThat(commandes.get(0).getLines()).hasSize(1);
    assertThat(commandes.get(1).getLines()).isEmpty();
    assertThat(commandes.get(2).getLines()).isEmpty();
  }
}
