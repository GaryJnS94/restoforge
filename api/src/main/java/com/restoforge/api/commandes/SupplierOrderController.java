package com.restoforge.api.commandes;

import com.restoforge.api.commandes.dto.SupplierOrderResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.restoforge.api.commandes.dto.SupplierOrderSummaryResponse;
import java.util.List;

@RestController
@RequestMapping("/supplier-orders")
public class SupplierOrderController {

  private final SupplierOrderService supplierOrderService;

  public SupplierOrderController(SupplierOrderService supplierOrderService) {
    this.supplierOrderService = supplierOrderService;
  }

  @GetMapping("/{id}")
  public SupplierOrderResponse getSupplierOrderById(@PathVariable Long id) {
    return SupplierOrderResponse.from(supplierOrderService.getSupplierOrderById(id));
  }

  @GetMapping
  public List<SupplierOrderSummaryResponse> getSupplierOrders() {
    return supplierOrderService.getSupplierOrders().stream()
        .map(SupplierOrderSummaryResponse::from)
        .toList();
  }

}