package com.restoforge.api.commandes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.restoforge.api.TestcontainersConfiguration;
import com.restoforge.api.commandes.dto.SupplierOrderCreateRequest;
import com.restoforge.api.commandes.dto.SupplierOrderLineCreateRequest;
import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.product.ProductRepository;
import com.restoforge.api.stock.supplier.Supplier;
import com.restoforge.api.stock.supplier.SupplierRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Test d'intégration de SupplierOrderService contre un PostgreSQL réel.
 *
 * <p>
 * Pas de {@code @Transactional} sur la classe : la transaction du test
 * masquerait le rollback du service, et le test d'atomicité ne prouverait rien.
 * Aucun profil n'est actif : la base part vide, chaque test crée ses données.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SupplierOrderServiceIntegrationTest {

  @Autowired
  private SupplierOrderService supplierOrderService;

  @Autowired
  private SupplierOrderRepository supplierOrderRepository;

  @Autowired
  private SupplierRepository supplierRepository;

  @Autowired
  private ProductRepository productRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private EntityManagerFactory entityManagerFactory;

  private Supplier metro;
  private Product farine;
  private Product oeufs;
  private Product cabillaud;

  @BeforeEach
  void creerLeCatalogue() {
    metro = supplierRepository.save(new Supplier("Metro"));
    Supplier planeteFish = supplierRepository.save(new Supplier("Planète Fish"));
    farine = productRepository.save(new Product(
        "Farine T55", "kg", new BigDecimal("0.95"), metro, new BigDecimal("20")));
    oeufs = productRepository.save(new Product(
        "Œufs", "unité", new BigDecimal("0.28"), metro, new BigDecimal("240")));
    cabillaud = productRepository.save(new Product(
        "Filet de cabillaud", "kg", new BigDecimal("18.50"), planeteFish, new BigDecimal("5")));
  }

  @AfterEach
  void nettoyer() {
    jdbcTemplate.update("DELETE FROM supplier_order_line");
    jdbcTemplate.update("DELETE FROM supplier_order");
    jdbcTemplate.update("DELETE FROM product");
    jdbcTemplate.update("DELETE FROM supplier");
  }

  @Test
  @DisplayName("Metro, 10 kg de farine et 360 œufs : brouillon, total 110,30")
  void createSupplierOrder_farineEtOeufs() {
    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of(
            new SupplierOrderLineCreateRequest(farine.getId(), new BigDecimal("10")),
            new SupplierOrderLineCreateRequest(oeufs.getId(), new BigDecimal("360")))));

    SupplierOrder relu = supplierOrderService.getSupplierOrderById(created.getId());

    assertThat(relu.getStatus()).isEqualTo(SupplierOrderStatus.DRAFT);
    assertThat(relu.getCreatedAt()).isNotNull();
    assertThat(relu.getLines()).hasSize(2);
    assertThat(relu.getTotal()).isEqualByComparingTo("110.30");
    assertThat(relu.getLines().get(0).getUnitPrice()).isEqualByComparingTo("0.95");
    assertThat(relu.getLines().get(1).getUnitPrice()).isEqualByComparingTo("0.28");
  }

  @Test
  @DisplayName("règle 10 — un changement de prix catalogue ne modifie pas la commande")
  void createSupplierOrder_prixFigeApresCreation() {
    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of(
            new SupplierOrderLineCreateRequest(farine.getId(), new BigDecimal("10")),
            new SupplierOrderLineCreateRequest(oeufs.getId(), new BigDecimal("360")))));

    farine.setUnitPrice(new BigDecimal("1.50"));
    productRepository.save(farine);

    SupplierOrder relu = supplierOrderService.getSupplierOrderById(created.getId());
    assertThat(relu.getLines().getFirst().getUnitPrice()).isEqualByComparingTo("0.95");
    assertThat(relu.getTotal()).isEqualByComparingTo("110.30");
  }

  @Test
  @DisplayName("lines vide : un brouillon peut attendre ses produits")
  void createSupplierOrder_sansLigne() {
    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of()));

    SupplierOrder relu = supplierOrderService.getSupplierOrderById(created.getId());
    assertThat(relu.getStatus()).isEqualTo(SupplierOrderStatus.DRAFT);
    assertThat(relu.getLines()).isEmpty();
    assertThat(relu.getTotal()).isEqualByComparingTo("0");
  }

  @Test
  @DisplayName("règles 3 et 8 — SENT fige la commande sans toucher au stock")
  void updateSupplierOrderStatus_sent_stockInchange() {
    farine.replaceStock(new BigDecimal("2.500"));
    productRepository.save(farine);
    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of(
            new SupplierOrderLineCreateRequest(farine.getId(), new BigDecimal("9.500")))));

    SupplierOrder sent = supplierOrderService.updateSupplierOrderStatus(created.getId(), "SENT");

    assertThat(sent.getStatus()).isEqualTo(SupplierOrderStatus.SENT);
    assertThat(sent.getSentAt()).isNotNull();
    Product relu = productRepository.findById(farine.getId()).orElseThrow();
    assertThat(relu.getStock()).isEqualByComparingTo("2.500");
  }

  @Test
  @DisplayName("règle 3 — un second envoi est refusé")
  void updateSupplierOrderStatus_secondEnvoiRefuse() {
    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of(
            new SupplierOrderLineCreateRequest(farine.getId(), new BigDecimal("10")))));
    supplierOrderService.updateSupplierOrderStatus(created.getId(), "SENT");

    assertThatThrownBy(() -> supplierOrderService.updateSupplierOrderStatus(created.getId(), "SENT"))
        .isInstanceOf(InvalidSupplierOrderStatusTransitionException.class);

    SupplierOrder relu = supplierOrderService.getSupplierOrderById(created.getId());
    assertThat(relu.getStatus()).isEqualTo(SupplierOrderStatus.SENT);
  }

  @Test
  @DisplayName("règle 19 — un brouillon sans ligne ne s'envoie pas")
  void updateSupplierOrderStatus_sansLigneRefuse() {
    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of()));

    assertThatThrownBy(() -> supplierOrderService.updateSupplierOrderStatus(created.getId(), "SENT"))
        .isInstanceOf(EmptySupplierOrderException.class);

    SupplierOrder relu = supplierOrderService.getSupplierOrderById(created.getId());
    assertThat(relu.getStatus()).isEqualTo(SupplierOrderStatus.DRAFT);
    assertThat(relu.getSentAt()).isNull();
  }

  @Test
  @DisplayName("deux envois concurrents : le second échoue et sentAt du premier reste")
  void updateSupplierOrderStatus_envoisConcurrents_secondEchoue() {
    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of(
            new SupplierOrderLineCreateRequest(farine.getId(), new BigDecimal("10")))));
    Long id = created.getId();

    EntityManager firstEm = entityManagerFactory.createEntityManager();
    EntityManager secondEm = entityManagerFactory.createEntityManager();
    try {
      firstEm.getTransaction().begin();
      secondEm.getTransaction().begin();
      SupplierOrder first = loadWithLines(firstEm, id);
      SupplierOrder second = loadWithLines(secondEm, id);

      first.markSent();
      firstEm.getTransaction().commit();

      second.markSent();
      assertThatThrownBy(() -> secondEm.getTransaction().commit())
          .matches(ex -> causedByOptimisticLock(ex));
    } finally {
      rollbackIfActive(firstEm);
      rollbackIfActive(secondEm);
      firstEm.close();
      secondEm.close();
    }

    SupplierOrder relu = supplierOrderService.getSupplierOrderById(id);
    assertThat(relu.getStatus()).isEqualTo(SupplierOrderStatus.SENT);
    assertThat(relu.getSentAt()).isNotNull();
    Long version = jdbcTemplate.queryForObject(
        "SELECT version FROM supplier_order WHERE id = ?", Long.class, id);
    assertThat(version).isEqualTo(1L);
  }

  @Test
  @DisplayName("règle 12 — la deuxième ligne refusée n'enregistre ni commande ni première ligne")
  void createSupplierOrder_deuxiemeLigneRefusee_rienEnregistre() {
    long commandesAvant = count("supplier_order");
    long lignesAvant = count("supplier_order_line");

    assertThatThrownBy(() -> supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(metro.getId(), List.of(
            new SupplierOrderLineCreateRequest(farine.getId(), new BigDecimal("10")),
            new SupplierOrderLineCreateRequest(cabillaud.getId(), new BigDecimal("1"))))))
        .isInstanceOf(ProductNotFromSupplierException.class);

    assertThat(count("supplier_order")).isEqualTo(commandesAvant);
    assertThat(count("supplier_order_line")).isEqualTo(lignesAvant);
    assertThat(supplierOrderRepository.findAll()).isEmpty();
  }

  private long count(String table) {
    Long value = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    return value == null ? 0 : value;
  }

  private static SupplierOrder loadWithLines(EntityManager entityManager, Long id) {
    return entityManager.createQuery(
            "select o from SupplierOrder o join fetch o.lines where o.id = :id",
            SupplierOrder.class)
        .setParameter("id", id)
        .getSingleResult();
  }

  private static void rollbackIfActive(EntityManager entityManager) {
    if (entityManager.getTransaction().isActive()) {
      entityManager.getTransaction().rollback();
    }
  }

  private static boolean causedByOptimisticLock(Throwable error) {
    for (Throwable current = error; current != null; current = current.getCause()) {
      if (current instanceof OptimisticLockException
          || current instanceof OptimisticLockingFailureException) {
        return true;
      }
    }
    return false;
  }
}
