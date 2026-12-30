package com.restoforge.api.stock.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.restoforge.api.TestcontainersConfiguration;
import com.restoforge.api.stock.supplier.Supplier;
import java.math.BigDecimal;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * Test d'intégration de ProductRepository contre un PostgreSQL réel.
 *
 * <p>
 * {@code @DataJpaTest} ne démarre que la couche JPA (entités, repositories,
 * Flyway), pas les controllers ni les services. Chaque test s'exécute dans une
 * transaction annulée à la fin : les tests ne se polluent pas entre eux.
 *
 * <p>
 * Aucun profil n'est actif : la base part vide (pas de seed V100), chaque test
 * crée donc ses propres données.
 */
@DataJpaTest
// Par défaut, @DataJpaTest remplace la DataSource par une base embarquée en
// mémoire. NONE conserve le PostgreSQL fourni par Testcontainers.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class ProductRepositoryTest {

  @Autowired
  private ProductRepository productRepository;

  @Autowired
  private TestEntityManager entityManager;

  private Supplier metro;

  @BeforeEach
  void creerUnFournisseur() {
    // product.supplier_id est NOT NULL : un produit exige un fournisseur en base.
    metro = entityManager.persist(new Supplier("Metro"));
  }

  @Test
  @DisplayName("findAll renvoie tous les produits enregistrés")
  void findAllRenvoieLesProduitsEnregistres() {
    productRepository.save(produit("Farine T55", "0.95", "20"));
    productRepository.save(produit("Beurre doux", "8.40", "6"));
    viderLeCache();

    List<Product> produits = productRepository.findAll();

    assertThat(produits)
        .extracting(Product::getName)
        .containsExactlyInAnyOrder("Farine T55", "Beurre doux");
  }

  @Test
  @DisplayName("findById relit un produit identique à celui enregistré")
  void findByIdRelitLeProduitEnregistre() {
    Long id = productRepository.save(produit("Beurre doux", "8.40", "6")).getId();
    viderLeCache();

    Product relu = productRepository.findById(id).orElseThrow();

    assertThat(relu.getName()).isEqualTo("Beurre doux");
    assertThat(relu.getUnit()).isEqualTo("kg");
    // BigDecimal : comparaison par valeur (compareTo), jamais equals —
    // 8.4 et 8.40 ne sont pas equals.
    assertThat(relu.getUnitPrice()).isEqualByComparingTo("8.40");
    assertThat(relu.getAlertThreshold()).isEqualByComparingTo("6");
    // Valeur initialisée en Java par le constructeur métier.
    assertThat(relu.getStock()).isEqualByComparingTo("0");
    assertThat(relu.getSupplier().getId()).isEqualTo(metro.getId());
  }

  @Test
  @DisplayName("findById renvoie un Optional vide pour un id inconnu")
  void findByIdRenvoieVidePourUnIdInconnu() {
    assertThat(productRepository.findById(999_999L)).isEmpty();
  }

  @Test
  @DisplayName("règle 14 — findAllBelowThreshold exclut stock égal au seuil")
  void findAllBelowThreshold_strictementInferieur() {
    Product sousSeuil = produit("Farine T55", "0.95", "20");
    sousSeuil.replaceStock(new BigDecimal("19.999"));
    productRepository.save(sousSeuil);

    Product auSeuil = produit("Beurre", "8.40", "6");
    auSeuil.replaceStock(new BigDecimal("6"));
    productRepository.save(auSeuil);
    viderLeCache();

    assertThat(productRepository.findAllBelowThreshold())
        .extracting(Product::getName)
        .containsExactly("Farine T55");
  }

  @Test
  @DisplayName("règle 5 — findBySupplierId ne renvoie que les produits du fournisseur")
  void findBySupplierId_uniquementCeFournisseur() {
    Supplier autre = entityManager.persist(new Supplier("Planète Fish"));
    productRepository.save(produit("Farine T55", "0.95", "20"));
    productRepository.save(new Product(
        "Filet de cabillaud", "kg", new BigDecimal("18.50"), autre, new BigDecimal("5")));
    viderLeCache();

    List<Product> produits = productRepository.findBySupplierId(metro.getId());

    assertThat(produits).extracting(Product::getName).containsExactly("Farine T55");
    assertThat(Hibernate.isInitialized(produits.getFirst().getSupplier())).isTrue();
    assertThat(produits.getFirst().getSupplier().getName()).isEqualTo("Metro");
  }

  @Test
  @DisplayName("règle 14 — findBySupplierIdBelowThreshold exclut stock égal au seuil")
  void findBySupplierIdBelowThreshold_strictementInferieur() {
    Product sousSeuil = produit("Beurre doux", "8.40", "6");
    sousSeuil.replaceStock(new BigDecimal("2.5"));
    productRepository.save(sousSeuil);

    Product auSeuil = produit("Huile de tournesol", "2.10", "10");
    auSeuil.replaceStock(new BigDecimal("10"));
    productRepository.save(auSeuil);

    Supplier autre = entityManager.persist(new Supplier("Planète Fish"));
    Product autreSousSeuil = new Product(
        "Filet de cabillaud", "kg", new BigDecimal("18.50"), autre, new BigDecimal("5"));
    autreSousSeuil.replaceStock(BigDecimal.ZERO);
    productRepository.save(autreSousSeuil);
    viderLeCache();

    assertThat(productRepository.findBySupplierIdBelowThreshold(metro.getId()))
        .extracting(Product::getName)
        .containsExactly("Beurre doux");
  }

  @Test
  @DisplayName("findBySupplierId renvoie une liste vide si le fournisseur n'a pas de produit")
  void findBySupplierId_sansProduit() {
    Supplier vide = entityManager.persist(new Supplier("Sans catalogue"));
    viderLeCache();

    assertThat(productRepository.findBySupplierId(vide.getId())).isEmpty();
  }

  @Test
  @DisplayName("existsOrderLineForProduct vrai si une ligne référence le produit")
  void existsOrderLineForProduct_referencee() {
    Long productId = productRepository.save(produit("Farine T55", "0.95", "20")).getId();
    var orderId = (Number) entityManager.getEntityManager().createNativeQuery(
        "INSERT INTO supplier_order (supplier_id, status) VALUES (:supplierId, 'DRAFT') RETURNING id")
      .setParameter("supplierId", metro.getId())
      .getSingleResult();
    entityManager.getEntityManager().createNativeQuery(
        """
        INSERT INTO supplier_order_line (supplier_order_id, product_id, quantity, unit_price)
        VALUES (:orderId, :productId, 2, 0.95)
        """)
        .setParameter("orderId", orderId.longValue())
        .setParameter("productId", productId)
        .executeUpdate();
    viderLeCache();

    assertThat(productRepository.existsOrderLineForProduct(productId)).isTrue();
    assertThat(productRepository.existsOrderLineForProduct(999_999L)).isFalse();
  }

  @Test
  @DisplayName("existsBySupplierId détecte les produits d'un fournisseur")
  void existsBySupplierId() {
    productRepository.save(produit("Farine T55", "0.95", "20"));
    viderLeCache();

    assertThat(productRepository.existsBySupplierId(metro.getId())).isTrue();
    assertThat(productRepository.existsBySupplierId(999_999L)).isFalse();
  }

  /**
   * Écrit les INSERT en attente puis vide le cache de premier niveau
   * d'Hibernate. Sans cela, findById renverrait l'objet encore en mémoire, sans
   * interroger la base : le test passerait sans rien prouver.
   */
  private void viderLeCache() {
    entityManager.flush();
    entityManager.clear();
  }

  private Product produit(String nom, String prix, String seuil) {
    return new Product(nom, "kg", new BigDecimal(prix), metro, new BigDecimal(seuil));
  }
}