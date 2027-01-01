package com.restoforge.api.commandes;

/**
 * Règle 3 : le cycle est DRAFT → SENT → RECEIVED, sans saut ni retour.
 * Le web traduit en 409.
 */
public class InvalidSupplierOrderStatusTransitionException extends RuntimeException {

  public InvalidSupplierOrderStatusTransitionException(String message) {
    super(message);
  }

  public static InvalidSupplierOrderStatusTransitionException alreadySentOrReceived(
      Long id, SupplierOrderStatus current) {
    return new InvalidSupplierOrderStatusTransitionException(
        "Supplier order " + id + " cannot be sent because it is already " + current);
  }

  public static InvalidSupplierOrderStatusTransitionException requestedDraft() {
    return new InvalidSupplierOrderStatusTransitionException(
        "Cannot set supplier order status back to DRAFT");
  }

  public static InvalidSupplierOrderStatusTransitionException requestedReceived() {
    return new InvalidSupplierOrderStatusTransitionException(
        "Cannot set supplier order status to RECEIVED yet");
  }
}
