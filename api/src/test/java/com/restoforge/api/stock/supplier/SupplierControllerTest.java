package com.restoforge.api.stock.supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restoforge.api.stock.product.Product;
import com.restoforge.api.stock.product.ProductService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SupplierController.class)
class SupplierControllerTest {

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  SupplierService supplierService;

  @MockitoBean
  ProductService productService;

  @Test
  void getAllSuppliers_returns200() throws Exception {
    when(supplierService.getAllSuppliers()).thenReturn(List.of(new Supplier("Metro")));

    mockMvc.perform(get("/suppliers"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("Metro"));
  }

  @Test
  void getSupplierProducts_returns200WithSuggestedQuantity() throws Exception {
    Supplier metro = new Supplier("Metro");
    Product beurre = new Product(
        "Beurre doux", "kg", new BigDecimal("8.40"), metro, new BigDecimal("6"));
    beurre.replaceStock(new BigDecimal("2.5"));
    when(productService.getProductsBySupplier(1L, false)).thenReturn(List.of(beurre));

    mockMvc.perform(get("/suppliers/1/products"))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$[0].name").value("Beurre doux"))
        .andExpect(jsonPath("$[0].belowThreshold").value(true))
        .andExpect(jsonPath("$[0].suggestedQuantity").value(9.5));
  }

  @Test
  void getSupplierProducts_aboveThreshold_suggestedQuantityIsNull() throws Exception {
    Supplier metro = new Supplier("Metro");
    Product huile = new Product(
        "Huile de tournesol", "L", new BigDecimal("2.10"), metro, new BigDecimal("10"));
    huile.replaceStock(new BigDecimal("15"));
    when(productService.getProductsBySupplier(1L, false)).thenReturn(List.of(huile));

    mockMvc.perform(get("/suppliers/1/products"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].belowThreshold").value(false))
        .andExpect(jsonPath("$[0].suggestedQuantity").value((Object) null));
  }

  @Test
  void getSupplierProducts_supplierWithoutProducts_returns200EmptyList() throws Exception {
    when(productService.getProductsBySupplier(1L, false)).thenReturn(List.of());

    mockMvc.perform(get("/suppliers/1/products"))
        .andExpect(status().isOk())
        .andExpect(content().json("[]"));
  }

  @Test
  void getSupplierProducts_belowThreshold_passesFlagToService() throws Exception {
    when(productService.getProductsBySupplier(1L, true)).thenReturn(List.of());

    mockMvc.perform(get("/suppliers/1/products").param("belowThreshold", "true"))
        .andExpect(status().isOk());

    verify(productService).getProductsBySupplier(1L, true);
  }

  @Test
  void getSupplierProducts_unknownSupplier_returns404ProblemDetail() throws Exception {
    when(productService.getProductsBySupplier(999L, false))
        .thenThrow(new SupplierNotFoundException(999L));

    mockMvc.perform(get("/suppliers/999/products"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void createSupplier_returns201() throws Exception {
    Supplier supplier = new Supplier("Metro");
    when(supplierService.createSupplier(any())).thenReturn(supplier);

    mockMvc.perform(post("/suppliers")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Metro\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"));
  }

  @Test
  void createSupplier_blankName_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/suppliers")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void deleteSupplier_referenced_returns409() throws Exception {
    doThrow(new SupplierReferencedException(1L)).when(supplierService).deleteSupplier(1L);

    mockMvc.perform(delete("/suppliers/1"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void updateSupplier_unknownId_returns404() throws Exception {
    when(supplierService.updateSupplier(eq(99L), any()))
        .thenThrow(new SupplierNotFoundException(99L));

    mockMvc.perform(put("/suppliers/99")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Metro\"}"))
        .andExpect(status().isNotFound());
  }
}