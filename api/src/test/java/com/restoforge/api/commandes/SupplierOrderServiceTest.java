package com.restoforge.api.commandes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.restoforge.api.commandes.dto.SupplierOrderCreateRequest;
import com.restoforge.api.commandes.dto.SupplierOrderLineCreateRequest;
import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.product.ProductNotFoundInRequestException;
import com.restoforge.api.stock.product.ProductRepository;
import com.restoforge.api.stock.supplier.Supplier;
import com.restoforge.api.stock.supplier.SupplierNotFoundInRequestException;
import com.restoforge.api.stock.supplier.SupplierRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SupplierOrderServiceTest {

  @Mock
  private SupplierOrderRepository supplierOrderRepository;

  @Mock
  private SupplierRepository supplierRepository;

  @Mock
  private ProductRepository productRepository;

  @InjectMocks
  private SupplierOrderService supplierOrderService;

  @Test
  @DisplayName("règle 10 — create recopie le prix catalogue sur chaque ligne")
  void createSupplierOrder_recopieLePrixCatalogue() {
    Supplier metro = supplier(1L, "Metro");
    Product farine = product(1L, "Farine T55", "0.95", metro);
    when(supplierRepository.findById(1L)).thenReturn(Optional.of(metro));
    when(productRepository.findById(1L)).thenReturn(Optional.of(farine));
    SupplierOrder[] saved = new SupplierOrder[1];
    when(supplierOrderRepository.save(any(SupplierOrder.class)))
        .thenAnswer(invocation -> {
          SupplierOrder order = invocation.getArgument(0);
          ReflectionTestUtils.setField(order, "id", 2L);
          saved[0] = order;
          return order;
        });
    when(supplierOrderRepository.findById(2L))
        .thenAnswer(invocation -> Optional.ofNullable(saved[0]));

    SupplierOrder created = supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(1L, List.of(
            new SupplierOrderLineCreateRequest(1L, new BigDecimal("10")))));

    assertThat(created.getStatus()).isEqualTo(SupplierOrderStatus.DRAFT);
    assertThat(created.getLines()).hasSize(1);
    assertThat(created.getLines().getFirst().getUnitPrice()).isEqualByComparingTo("0.95");
    assertThat(created.getTotal()).isEqualByComparingTo("9.50");
  }

  @Test
  @DisplayName("create lève SupplierNotFoundInRequestException si fournisseur inconnu")
  void createSupplierOrder_fournisseurInconnu() {
    when(supplierRepository.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(99L, List.of())))
        .isInstanceOf(SupplierNotFoundInRequestException.class)
        .hasMessageContaining("99");
    verify(supplierOrderRepository, never()).save(any());
  }

  @Test
  @DisplayName("create lève ProductNotFoundInRequestException si produit inconnu")
  void createSupplierOrder_produitInconnu() {
    Supplier metro = supplier(1L, "Metro");
    when(supplierRepository.findById(1L)).thenReturn(Optional.of(metro));
    when(productRepository.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(1L, List.of(
            new SupplierOrderLineCreateRequest(99L, new BigDecimal("1"))))))
        .isInstanceOf(ProductNotFoundInRequestException.class)
        .hasMessageContaining("99");
    verify(supplierOrderRepository, never()).save(any());
  }

  @Test
  @DisplayName("règle 12 — create refuse un produit d'un autre fournisseur")
  void createSupplierOrder_produitAutreFournisseur() {
    Supplier metro = supplier(1L, "Metro");
    Supplier poisson = supplier(2L, "Planète Fish");
    Product cabillaud = product(6L, "Filet de cabillaud", "18.50", poisson);
    when(supplierRepository.findById(1L)).thenReturn(Optional.of(metro));
    when(productRepository.findById(6L)).thenReturn(Optional.of(cabillaud));

    assertThatThrownBy(() -> supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(1L, List.of(
            new SupplierOrderLineCreateRequest(6L, new BigDecimal("1"))))))
        .isInstanceOf(ProductNotFromSupplierException.class);
    verify(supplierOrderRepository, never()).save(any());
  }

  @Test
  @DisplayName("règle 11 — create refuse le même produit deux fois")
  void createSupplierOrder_produitEnDouble() {
    Supplier metro = supplier(1L, "Metro");
    Product farine = product(1L, "Farine T55", "0.95", metro);
    when(supplierRepository.findById(1L)).thenReturn(Optional.of(metro));
    when(productRepository.findById(1L)).thenReturn(Optional.of(farine));

    assertThatThrownBy(() -> supplierOrderService.createSupplierOrder(
        new SupplierOrderCreateRequest(1L, List.of(
            new SupplierOrderLineCreateRequest(1L, new BigDecimal("10")),
            new SupplierOrderLineCreateRequest(1L, new BigDecimal("2"))))))
        .isInstanceOf(DuplicateProductInSupplierOrderException.class)
        .hasMessageContaining("1");
    verify(supplierOrderRepository, never()).save(any());
  }

  private static Supplier supplier(Long id, String name) {
    Supplier supplier = new Supplier(name);
    ReflectionTestUtils.setField(supplier, "id", id);
    return supplier;
  }

  private static Product product(Long id, String name, String price, Supplier supplier) {
    Product product = new Product(name, "kg", new BigDecimal(price), supplier, new BigDecimal("1"));
    ReflectionTestUtils.setField(product, "id", id);
    return product;
  }
}
