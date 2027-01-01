package com.restoforge.api.commandes;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.product.ProductNotFoundInRequestException;
import com.restoforge.api.stock.supplier.Supplier;
import com.restoforge.api.stock.supplier.SupplierNotFoundInRequestException;
import java.math.BigDecimal;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.OptimisticLockingFailureException;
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

  @Test
  void createSupplierOrder_returns201WithLocationAndBody() throws Exception {
    Supplier metro = new Supplier("Metro");
    Product farine = new Product(
        "Farine T55", "kg", new BigDecimal("0.95"), metro, new BigDecimal("20"));
    Product oeufs = new Product(
        "Œufs", "unité", new BigDecimal("0.28"), metro, new BigDecimal("240"));
    SupplierOrder order = new SupplierOrder(metro);
    SupplierOrderLine ligneFarine = new SupplierOrderLine(
        order, farine, new BigDecimal("10"), new BigDecimal("0.95"));
    SupplierOrderLine ligneOeufs = new SupplierOrderLine(
        order, oeufs, new BigDecimal("360"), new BigDecimal("0.28"));
    order.getLines().add(ligneFarine);
    order.getLines().add(ligneOeufs);
    ReflectionTestUtils.setField(metro, "id", 1L);
    ReflectionTestUtils.setField(farine, "id", 1L);
    ReflectionTestUtils.setField(oeufs, "id", 3L);
    ReflectionTestUtils.setField(order, "id", 2L);
    ReflectionTestUtils.setField(ligneFarine, "id", 10L);
    ReflectionTestUtils.setField(ligneOeufs, "id", 11L);
    when(supplierOrderService.createSupplierOrder(any())).thenReturn(order);

    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"supplierId":1,"lines":[
                  {"productId":1,"quantity":10},
                  {"productId":3,"quantity":360}]}"""))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", Matchers.endsWith("/supplier-orders/2")))
        .andExpect(jsonPath("$.id").value(2))
        .andExpect(jsonPath("$.status").value("DRAFT"))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.total").value(110.30))
        .andExpect(jsonPath("$.lines.length()").value(2));
  }

  @Test
  void createSupplierOrder_emptyLines_returns201() throws Exception {
    Supplier metro = new Supplier("Metro");
    SupplierOrder order = new SupplierOrder(metro);
    ReflectionTestUtils.setField(metro, "id", 1L);
    ReflectionTestUtils.setField(order, "id", 3L);
    when(supplierOrderService.createSupplierOrder(any())).thenReturn(order);

    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[]}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("DRAFT"))
        .andExpect(jsonPath("$.total").value(0))
        .andExpect(jsonPath("$.lines.length()").value(0));
  }

  @Test
  void createSupplierOrder_missingSupplierId_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"lines\":[]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(400));
  }

  @Test
  void createSupplierOrder_missingLines_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createSupplierOrder_missingProductId_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"quantity\":10}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createSupplierOrder_missingQuantity_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"productId\":1}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createSupplierOrder_zeroQuantity_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"productId\":1,\"quantity\":0}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createSupplierOrder_negativeQuantity_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"productId\":1,\"quantity\":-1}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createSupplierOrder_tooManyDecimals_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"productId\":1,\"quantity\":1.0001}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createSupplierOrder_quantityAboveUpperBound_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"productId\":1,\"quantity\":10000000}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(400));
  }

  @Test
  void createSupplierOrder_nullLine_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[null]}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(400));
  }

  @Test
  void createSupplierOrder_unknownSupplier_returns422ProblemDetail() throws Exception {
    when(supplierOrderService.createSupplierOrder(any()))
        .thenThrow(new SupplierNotFoundInRequestException(99L));

    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":99,\"lines\":[]}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(422));
  }

  @Test
  void createSupplierOrder_unknownProduct_returns422ProblemDetail() throws Exception {
    when(supplierOrderService.createSupplierOrder(any()))
        .thenThrow(new ProductNotFoundInRequestException(99L));

    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"productId\":99,\"quantity\":1}]}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.status").value(422));
  }

  @Test
  void createSupplierOrder_productFromOtherSupplier_returns422ProblemDetail() throws Exception {
    when(supplierOrderService.createSupplierOrder(any()))
        .thenThrow(new ProductNotFromSupplierException(6L, 1L));

    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"supplierId\":1,\"lines\":[{\"productId\":6,\"quantity\":1}]}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.status").value(422));
  }

  @Test
  void createSupplierOrder_duplicateProduct_returns409ProblemDetail() throws Exception {
    when(supplierOrderService.createSupplierOrder(any()))
        .thenThrow(new DuplicateProductInSupplierOrderException(1L));

    mockMvc.perform(post("/supplier-orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"supplierId":1,"lines":[
                  {"productId":1,"quantity":10},
                  {"productId":1,"quantity":2}]}"""))
        .andExpect(status().isConflict())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void updateSupplierOrderStatus_sent_returns200WithFullOrder() throws Exception {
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
    order.markSent();
    when(supplierOrderService.updateSupplierOrderStatus(1L, "SENT")).thenReturn(order);

    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"SENT\"}"))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.status").value("SENT"))
        .andExpect(jsonPath("$.sentAt").exists())
        .andExpect(jsonPath("$.receivedAt").value((Object) null))
        .andExpect(jsonPath("$.total").value(79.80))
        .andExpect(jsonPath("$.lines.length()").value(1));
  }

  @Test
  void updateSupplierOrderStatus_alreadySent_returns409ProblemDetail() throws Exception {
    when(supplierOrderService.updateSupplierOrderStatus(1L, "SENT"))
        .thenThrow(InvalidSupplierOrderStatusTransitionException.alreadySentOrReceived(
            1L, SupplierOrderStatus.SENT));

    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"SENT\"}"))
        .andExpect(status().isConflict())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(409))
        .andExpect(jsonPath("$.detail").value(
            "Supplier order 1 cannot be sent because it is already SENT"));
  }

  @Test
  void updateSupplierOrderStatus_emptyOrder_returns409WithDifferentMessage() throws Exception {
    when(supplierOrderService.updateSupplierOrderStatus(3L, "SENT"))
        .thenThrow(new EmptySupplierOrderException(3L));

    mockMvc.perform(patch("/supplier-orders/3/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"SENT\"}"))
        .andExpect(status().isConflict())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value(
            "Supplier order 3 cannot be sent because it has no lines"));
  }

  @Test
  void updateSupplierOrderStatus_requestedDraft_returns409ProblemDetail() throws Exception {
    when(supplierOrderService.updateSupplierOrderStatus(1L, "DRAFT"))
        .thenThrow(InvalidSupplierOrderStatusTransitionException.requestedDraft());

    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"DRAFT\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void updateSupplierOrderStatus_requestedReceived_returns409ProblemDetail() throws Exception {
    when(supplierOrderService.updateSupplierOrderStatus(1L, "RECEIVED"))
        .thenThrow(InvalidSupplierOrderStatusTransitionException.requestedReceived());

    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"RECEIVED\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void updateSupplierOrderStatus_cancelled_returns400ProblemDetail() throws Exception {
    when(supplierOrderService.updateSupplierOrderStatus(1L, "CANCELLED"))
        .thenThrow(new InvalidSupplierOrderStatusException("CANCELLED"));

    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"CANCELLED\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail").value("Unknown supplier order status: CANCELLED"));
  }

  @Test
  void updateSupplierOrderStatus_missingStatus_returns400ProblemDetail() throws Exception {
    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void updateSupplierOrderStatus_unknownId_returns404ProblemDetail() throws Exception {
    when(supplierOrderService.updateSupplierOrderStatus(999L, "SENT"))
        .thenThrow(new SupplierOrderNotFoundException(999L));

    mockMvc.perform(patch("/supplier-orders/999/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"SENT\"}"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void updateSupplierOrderStatus_malformedJson_returns400ProblemDetailWithoutClassName()
      throws Exception {
    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{broken"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail").value("Malformed JSON request"))
        .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("Exception"))))
        .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("com.restoforge"))));
  }

  @Test
  void updateSupplierOrderStatus_concurrentModification_returns409ProblemDetail()
      throws Exception {
    when(supplierOrderService.updateSupplierOrderStatus(1L, "SENT"))
        .thenThrow(new OptimisticLockingFailureException(
            "Object of class [com.restoforge.api.commandes.SupplierOrder] with identifier [1]"));

    mockMvc.perform(patch("/supplier-orders/1/status")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"SENT\"}"))
        .andExpect(status().isConflict())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(409))
        .andExpect(jsonPath("$.detail").value("Supplier order was modified concurrently"))
        .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("com.restoforge"))));
  }
}
