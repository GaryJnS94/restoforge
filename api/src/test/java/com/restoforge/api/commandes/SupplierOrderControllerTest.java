package com.restoforge.api.commandes;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.supplier.Supplier;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Test de la couche web : seuls SupplierOrderController et GlobalExceptionHandler
 * sont chargés. Le service est remplacé par un mock ; aucune base n'est démarrée.
 */
@WebMvcTest(SupplierOrderController.class)
class SupplierOrderControllerTest {

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  SupplierOrderService supplierOrderService;

  @Test
  void getSupplierOrders_returns200WithSummaryWithoutLines() throws Exception {
    Supplier metro = new Supplier("Metro");
    Product beurre = new Product(
        "Beurre doux", "kg", new BigDecimal("8.40"), metro, new BigDecimal("6"));
    SupplierOrder order = new SupplierOrder(metro);
    SupplierOrderLine line = new SupplierOrderLine(
        order, beurre, new BigDecimal("9.500"), new BigDecimal("8.40"));
    order.getLines().add(line);
    ReflectionTestUtils.setField(metro, "id", 1L);
    ReflectionTestUtils.setField(beurre, "id", 4L);
    ReflectionTestUtils.setField(order, "id", 1L);
    ReflectionTestUtils.setField(line, "id", 2L);
    when(supplierOrderService.getSupplierOrders()).thenReturn(List.of(order));

    mockMvc.perform(get("/supplier-orders"))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$[0].id").value(1))
        .andExpect(jsonPath("$[0].supplierId").value(1))
        .andExpect(jsonPath("$[0].supplierName").value("Metro"))
        .andExpect(jsonPath("$[0].status").value("DRAFT"))
        .andExpect(jsonPath("$[0].createdAt").exists())
        .andExpect(jsonPath("$[0].lineCount").value(1))
        .andExpect(jsonPath("$[0].total").value(79.80))
        .andExpect(jsonPath("$[0].lines").doesNotExist())
        .andExpect(jsonPath("$[0].sentAt").doesNotExist())
        .andExpect(jsonPath("$[0].receivedAt").doesNotExist());
  }

  @Test
  void getSupplierOrders_emptyOrder_returnsZeroCountAndTotal() throws Exception {
    Supplier metro = new Supplier("Metro");
    SupplierOrder order = new SupplierOrder(metro);
    ReflectionTestUtils.setField(metro, "id", 1L);
    ReflectionTestUtils.setField(order, "id", 2L);
    when(supplierOrderService.getSupplierOrders()).thenReturn(List.of(order));

    mockMvc.perform(get("/supplier-orders"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(2))
        .andExpect(jsonPath("$[0].lineCount").value(0))
        .andExpect(jsonPath("$[0].total").value(0));
  }

  @Test
  void getSupplierOrderById_returns200WithTotals() throws Exception {
    Supplier metro = new Supplier("Metro");
    Product beurre = new Product(
        "Beurre doux", "kg", new BigDecimal("8.40"), metro, new BigDecimal("6"));
    SupplierOrder order = new SupplierOrder(metro);
    SupplierOrderLine line = new SupplierOrderLine(
        order, beurre, new BigDecimal("9.500"), new BigDecimal("8.40"));
    order.getLines().add(line);
    ReflectionTestUtils.setField(metro, "id", 1L);
    ReflectionTestUtils.setField(beurre, "id", 4L);
    ReflectionTestUtils.setField(order, "id", 1L);
    ReflectionTestUtils.setField(line, "id", 2L);
    when(supplierOrderService.getSupplierOrderById(1L)).thenReturn(order);

    mockMvc.perform(get("/supplier-orders/1"))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.supplierId").value(1))
        .andExpect(jsonPath("$.supplierName").value("Metro"))
        .andExpect(jsonPath("$.status").value("DRAFT"))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.sentAt").value((Object) null))
        .andExpect(jsonPath("$.receivedAt").value((Object) null))
        .andExpect(jsonPath("$.total").value(79.80))
        .andExpect(jsonPath("$.lines[0].id").value(2))
        .andExpect(jsonPath("$.lines[0].productId").value(4))
        .andExpect(jsonPath("$.lines[0].productName").value("Beurre doux"))
        .andExpect(jsonPath("$.lines[0].unit").value("kg"))
        .andExpect(jsonPath("$.lines[0].quantity").value(9.500))
        .andExpect(jsonPath("$.lines[0].unitPrice").value(8.40))
        .andExpect(jsonPath("$.lines[0].lineTotal").value(79.80));
  }

  @Test
  void getSupplierOrderById_unknownId_returns404ProblemDetail() throws Exception {
    when(supplierOrderService.getSupplierOrderById(999L))
        .thenThrow(new SupplierOrderNotFoundException(999L));

    mockMvc.perform(get("/supplier-orders/999"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404));
  }
}
