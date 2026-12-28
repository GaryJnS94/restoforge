package com.restoforge.api.commandes;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SupplierOrderService {

  private final SupplierOrderRepository supplierOrderRepository;

  public SupplierOrderService(SupplierOrderRepository supplierOrderRepository) {
    this.supplierOrderRepository = supplierOrderRepository;
  }

  public SupplierOrder getSupplierOrderById(Long id) {
    return supplierOrderRepository.findById(id)
        .orElseThrow(() -> new SupplierOrderNotFoundException(id));
  }

  public List<SupplierOrder> getSupplierOrders() {
    return supplierOrderRepository.findAllByOrderByCreatedAtDescIdDesc();
  }
}