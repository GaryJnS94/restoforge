package com.restoforge.api.stock.product;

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

import com.restoforge.api.stock.supplier.Supplier;
import com.restoforge.api.stock.supplier.SupplierNotFoundInRequestException;
import java.math.BigDecimal;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Test de la couche web : seuls ProductController et GlobalExceptionHandler sont chargés.
 * Le service est remplacé par un mock ; aucune base n'est démarrée.
 */
@WebMvcTest(ProductController.class)
class ProductControllerTest {

  @Autowired
  MockMvc mockMvc;

  @MockitoBean
  ProductService productService;

  @Test
  void getAllProducts_returns200WithSupplierName() throws Exception {
    Supplier supplier = new Supplier("Minoterie Dupont");
    Product product = new Product("Farine T55", "kg", new BigDecimal("1.20"),
        supplier, new BigDecimal("10"));
    when(productService.getAllProducts(false)).thenReturn(List.of(product));

    mockMvc.perform(get("/products"))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$[0].name").value("Farine T55"))
        .andExpect(jsonPath("$[0].supplierName").value("Minoterie Dupont"))
        .andExpect(jsonPath("$[0].belowThreshold").value(true))
        .andExpect(jsonPath("$[0].suggestedQuantity").value(20));
  }

  @Test
  void getAllProducts_aboveThreshold_suggestedQuantityIsNull() throws Exception {
    Supplier supplier = new Supplier("Metro");
    Product huile = new Product("Huile de tournesol", "L", new BigDecimal("2.10"),
        supplier, new BigDecimal("10"));
    huile.replaceStock(new BigDecimal("15"));
    when(productService.getAllProducts(false)).thenReturn(List.of(huile));

    mockMvc.perform(get("/products"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].belowThreshold").value(false))
        .andExpect(jsonPath("$[0].suggestedQuantity").value((Object) null));
  }

  @Test
  void getAllProducts_belowThreshold_passesFlagToService() throws Exception {
    when(productService.getAllProducts(true)).thenReturn(List.of());

    mockMvc.perform(get("/products").param("belowThreshold", "true"))
        .andExpect(status().isOk());

    verify(productService).getAllProducts(true);
  }

  @Test
  void getProductById_unknownId_returns404ProblemDetail() throws Exception {
    when(productService.getProductById(999L))
        .thenThrow(new ProductNotFoundException(999L));

    mockMvc.perform(get("/products/999"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void createProduct_returns201() throws Exception {
    Supplier supplier = new Supplier("Metro");
    Product product = new Product("Farine", "kg", new BigDecimal("1"), supplier, new BigDecimal("5"));
    when(productService.createProduct(any())).thenReturn(product);

    mockMvc.perform(post("/products")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name":"Farine","unit":"kg","unitPrice":1,"supplierId":1,"alertThreshold":5}"""))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.name").value("Farine"));
  }

  @Test
  void createProduct_blankName_returns400ProblemDetail() throws Exception {
    mockMvc.perform(post("/products")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name":"","unit":"kg","unitPrice":1,"supplierId":1,"alertThreshold":5}"""))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createProduct_unknownSupplierId_returns422ProblemDetail() throws Exception {
    when(productService.createProduct(any()))
        .thenThrow(new SupplierNotFoundInRequestException(99L));

    mockMvc.perform(post("/products")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name":"Farine","unit":"kg","unitPrice":1,"supplierId":99,"alertThreshold":5}"""))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.status").value(422));
  }

  @Test
  void updateProduct_returns200() throws Exception {
    Supplier supplier = new Supplier("Metro");
    Product product = new Product("Farine bio", "kg", new BigDecimal("2"), supplier, new BigDecimal("5"));
    when(productService.updateProduct(eq(1L), any())).thenReturn(product);

    mockMvc.perform(put("/products/1")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name":"Farine bio","unit":"kg","unitPrice":2,"supplierId":1,"alertThreshold":5}"""))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Farine bio"));
  }

  @Test
  void deleteProduct_returns204() throws Exception {
    mockMvc.perform(delete("/products/1"))
        .andExpect(status().isNoContent());
  }

  @Test
  void deleteProduct_referenced_returns409() throws Exception {
    doThrow(new ProductReferencedException(1L)).when(productService).deleteProduct(1L);

    mockMvc.perform(delete("/products/1"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void replaceProductStock_returns200() throws Exception {
    Supplier supplier = new Supplier("Metro");
    Product product = new Product("Farine", "kg", new BigDecimal("1"), supplier, new BigDecimal("5"));
    product.replaceStock(new BigDecimal("12.5"));
    when(productService.replaceProductStock(eq(1L), any(BigDecimal.class))).thenReturn(product);

    mockMvc.perform(put("/products/1/stock")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"stock\":12.5}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.stock").value(12.5));
  }

  @Test
  void replaceProductStock_negative_returns400ProblemDetail() throws Exception {
    mockMvc.perform(put("/products/1/stock")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"stock\":-1}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void createProduct_malformedJson_returns400ProblemDetailWithoutClassName() throws Exception {
    mockMvc.perform(post("/products")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{broken"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail").value("Malformed JSON request"))
        .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("Exception"))))
        .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("com.restoforge"))));
  }
}