package com.restoforge.api.commandes;

import com.restoforge.api.commandes.dto.SupplierOrderCreateRequest;
import com.restoforge.api.commandes.dto.SupplierOrderResponse;
import com.restoforge.api.commandes.dto.SupplierOrderStatusRequest;
import com.restoforge.api.commandes.dto.SupplierOrderSummaryResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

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

  @PostMapping
  public ResponseEntity<SupplierOrderResponse> createSupplierOrder(
      @Valid @RequestBody SupplierOrderCreateRequest request) {
    SupplierOrder created = supplierOrderService.createSupplierOrder(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(created.getId())
        .toUri();
    return ResponseEntity.created(location).body(SupplierOrderResponse.from(created));
  }

  @PatchMapping("/{id}/status")
  public SupplierOrderResponse updateSupplierOrderStatus(
      @PathVariable Long id, @Valid @RequestBody SupplierOrderStatusRequest request) {
    return SupplierOrderResponse.from(
        supplierOrderService.updateSupplierOrderStatus(id, request.status()));
  }
}
