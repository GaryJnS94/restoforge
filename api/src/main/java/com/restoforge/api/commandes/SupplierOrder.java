package com.restoforge.api.commandes;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import com.restoforge.api.stock.supplier.Supplier;
import jakarta.persistence.CascadeType;
import jakarta.persistence.OneToMany;
import java.util.List;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.util.ArrayList;

@Entity
@Table(name = "supplier_order")
public class SupplierOrder {

  @OneToMany(mappedBy = "supplierOrder", cascade = CascadeType.PERSIST)
  @OrderBy("id ASC")
  private List<SupplierOrderLine> lines = new ArrayList<>();

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "supplier_id", nullable = false)
  private Supplier supplier;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private SupplierOrderStatus status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "sent_at")
  private Instant sentAt;

  @Column(name = "received_at")
  private Instant receivedAt;

  @Version
  private Long version;

  protected SupplierOrder() {
  }

  /** Une commande naît toujours en brouillon (règle 3). */
  public SupplierOrder(Supplier supplier) {
    this.supplier = supplier;
    this.status = SupplierOrderStatus.DRAFT;
    this.createdAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public List<SupplierOrderLine> getLines() {
    return lines;
  }

  public Supplier getSupplier() {
    return supplier;
  }

  public SupplierOrderStatus getStatus() {
    return status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getSentAt() {
    return sentAt;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }

  public BigDecimal getTotal() {
    return lines.stream()
        .map(SupplierOrderLine::getLineTotal)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  /**
   * Règles 3, 8 et 19 : seul un brouillon avec au moins une ligne passe en
   * SENT. Le stock ne bouge pas.
   */
  public void markSent() {
    if (status != SupplierOrderStatus.DRAFT) {
      throw InvalidSupplierOrderStatusTransitionException.alreadySentOrReceived(id, status);
    }
    if (lines.isEmpty()) {
      throw new EmptySupplierOrderException(id);
    }
    this.status = SupplierOrderStatus.SENT;
    this.sentAt = Instant.now();
  }
}
