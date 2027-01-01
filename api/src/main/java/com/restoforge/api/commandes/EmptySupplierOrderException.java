package com.restoforge.api.commandes;

/**
 * Règle 19 : une commande sans ligne ne s'envoie pas. Le web traduit en 409.
 */
public class EmptySupplierOrderException extends RuntimeException {

  public EmptySupplierOrderException(Long id) {
    super("Supplier order " + id + " cannot be sent because it has no lines");
  }
}
