package com.restoforge.api.commandes;

import com.restoforge.api.stock.product.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import jakarta.persistence.OrderBy;
import java.util.ArrayList;
import java.math.RoundingMode;
@Entity
@Table(name = "supplier_order_line")
public class SupplierOrderLine {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "supplier_order_id", nullable = false)
  private SupplierOrder supplierOrder;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private Product product;

  @Column(nullable = false, precision = 10, scale = 3)
  private BigDecimal quantity;

  @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
  private BigDecimal unitPrice;

  /** Requis par Hibernate — ne pas utiliser dans le code métier. */
  protected SupplierOrderLine() {
  }

  public SupplierOrderLine(
      SupplierOrder supplierOrder, Product product, BigDecimal quantity, BigDecimal unitPrice) {
    this.supplierOrder = supplierOrder;
    this.product = product;
    this.quantity = quantity;
    this.unitPrice = unitPrice;
  }

  public Long getId() {
    return id;
  }

  public SupplierOrder getSupplierOrder() {
    return supplierOrder;
  }

  public Product getProduct() {
    return product;
  }

  public BigDecimal getQuantity() {
    return quantity;
  }

  public BigDecimal getUnitPrice() {
    return unitPrice;
  }
  public BigDecimal getLineTotal() {
    return quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
  }
}
