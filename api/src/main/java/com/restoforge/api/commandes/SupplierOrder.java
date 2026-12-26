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
import jakarta.persistence.OneToMany;
import java.util.List;
import jakarta.persistence.OrderBy;
import java.math.BigDecimal;
import java.util.ArrayList;
@Entity
@Table(name = "supplier_order")
public class SupplierOrder {

  @OneToMany(mappedBy = "supplierOrder")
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

  protected SupplierOrder() {
  }
  public SupplierOrder(Supplier supplier, SupplierOrderStatus status, Instant createdAt, Instant sentAt, Instant receivedAt) {
    this.supplier = supplier;
    this.status = status;
    this.createdAt = createdAt;
    this.sentAt = sentAt;
    this.receivedAt = receivedAt;
  }

  // getters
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
  // setters
  public void setLines(List<SupplierOrderLine> lines) {
    this.lines = lines;
  }
  public void setSupplier(Supplier supplier) {
    this.supplier = supplier;
  }
  public void setStatus(SupplierOrderStatus status) {
    this.status = status;
  }
  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
  public void setSentAt(Instant sentAt) {
    this.sentAt = sentAt;
  }
  public void setReceivedAt(Instant receivedAt) {
    this.receivedAt = receivedAt;
  }
}