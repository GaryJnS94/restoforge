package com.restoforge.api.commandes;

import com.restoforge.api.commandes.dto.SupplierOrderCreateRequest;
import com.restoforge.api.commandes.dto.SupplierOrderLineCreateRequest;
import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.product.ProductNotFoundInRequestException;
import com.restoforge.api.stock.product.ProductRepository;
import com.restoforge.api.stock.supplier.Supplier;
import com.restoforge.api.stock.supplier.SupplierNotFoundInRequestException;
import com.restoforge.api.stock.supplier.SupplierRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SupplierOrderService {

  private final SupplierOrderRepository supplierOrderRepository;
  private final SupplierRepository supplierRepository;
  private final ProductRepository productRepository;

  public SupplierOrderService(
      SupplierOrderRepository supplierOrderRepository,
      SupplierRepository supplierRepository,
      ProductRepository productRepository) {
    this.supplierOrderRepository = supplierOrderRepository;
    this.supplierRepository = supplierRepository;
    this.productRepository = productRepository;
  }

  public SupplierOrder getSupplierOrderById(Long id) {
    return supplierOrderRepository.findById(id)
        .orElseThrow(() -> new SupplierOrderNotFoundException(id));
  }

  public List<SupplierOrder> getSupplierOrders() {
    return supplierOrderRepository.findAllByOrderByCreatedAtDescIdDesc();
  }

  /**
   * Crée un brouillon. Toutes les lignes sont validées avant le premier
   * enregistrement : un refus n'écrit ni la commande ni aucune ligne.
   */
  @Transactional
  public SupplierOrder createSupplierOrder(SupplierOrderCreateRequest request) {
    Supplier supplier = supplierRepository.findById(request.supplierId())
        .orElseThrow(() -> new SupplierNotFoundInRequestException(request.supplierId()));

    List<Product> products = new ArrayList<>();
    Set<Long> seenProductIds = new HashSet<>();
    for (SupplierOrderLineCreateRequest line : request.lines()) {
      if (!seenProductIds.add(line.productId())) {
        throw new DuplicateProductInSupplierOrderException(line.productId());
      }
      Product product = productRepository.findById(line.productId())
          .orElseThrow(() -> new ProductNotFoundInRequestException(line.productId()));
      if (!product.getSupplier().getId().equals(supplier.getId())) {
        throw new ProductNotFromSupplierException(product.getId(), supplier.getId());
      }
      products.add(product);
    }

    SupplierOrder order = new SupplierOrder(supplier);
    for (int i = 0; i < request.lines().size(); i++) {
      SupplierOrderLineCreateRequest line = request.lines().get(i);
      Product product = products.get(i);
      // Règle 10 : le prix catalogue est recopié à la création de la ligne.
      order.getLines().add(new SupplierOrderLine(
          order, product, line.quantity(), product.getUnitPrice()));
    }
    SupplierOrder saved = supplierOrderRepository.save(order);
    // Recharge le graphe lu par SupplierOrderResponse hors session.
    return getSupplierOrderById(saved.getId());
  }

  /**
   * Passe un brouillon en SENT. Le stock n'est pas modifié (règle 8).
   */
  @Transactional
  public SupplierOrder updateSupplierOrderStatus(Long id, String requestedStatus) {
    SupplierOrder order = getSupplierOrderById(id);
    SupplierOrderStatus target = parseRequestedStatus(requestedStatus);
    if (target == SupplierOrderStatus.DRAFT) {
      throw InvalidSupplierOrderStatusTransitionException.requestedDraft();
    }
    if (target == SupplierOrderStatus.RECEIVED) {
      throw InvalidSupplierOrderStatusTransitionException.requestedReceived();
    }
    order.markSent();
    return getSupplierOrderById(id);
  }

  private static SupplierOrderStatus parseRequestedStatus(String requestedStatus) {
    try {
      return SupplierOrderStatus.valueOf(requestedStatus);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new InvalidSupplierOrderStatusException(requestedStatus);
    }
  }
}
