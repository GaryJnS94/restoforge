package com.restoforge.api.commandes;

/**
 * Règle 11 : un produit figure au plus une fois dans une commande. Le web
 * traduit en 409.
 */
public class DuplicateProductInSupplierOrderException extends RuntimeException {

  public DuplicateProductInSupplierOrderException(Long productId) {
    super("Product " + productId + " is already in this supplier order");
  }
}
