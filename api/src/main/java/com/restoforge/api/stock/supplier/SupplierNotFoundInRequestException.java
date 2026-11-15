package com.restoforge.api.stock.supplier;

/**
 * Fournisseur absent alors qu'un {@code supplierId} est porté par le corps
 * d'une requête produit. Distinct de {@link SupplierNotFoundException} (id dans
 * l'URL) : le web traduit en 422.
 */
public class SupplierNotFoundInRequestException extends RuntimeException {

  public SupplierNotFoundInRequestException(Long id) {
    super("Supplier not found with id: " + id);
  }
}