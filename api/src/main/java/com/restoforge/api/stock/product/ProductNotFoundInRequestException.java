package com.restoforge.api.stock.product;

/**
 * Produit absent alors qu'un {@code productId} est porté par le corps d'une
 * requête. Distinct de {@link ProductNotFoundException} (id dans l'URL) : le
 * web traduit en 422.
 */
public class ProductNotFoundInRequestException extends RuntimeException {

  public ProductNotFoundInRequestException(Long id) {
    super("Product not found with id: " + id);
  }
}
