package com.restoforge.api.commandes;

/**
 * Règle 12 : le produit d'une ligne n'appartient pas au fournisseur de la
 * commande. Le web traduit en 422.
 */
public class ProductNotFromSupplierException extends RuntimeException {

  public ProductNotFromSupplierException(Long productId, Long supplierId) {
    super("Product " + productId + " does not belong to supplier " + supplierId);
  }
}
