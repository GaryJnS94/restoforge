package com.restoforge.api.commandes;

/**
 * Statut absent, illisible ou hors du cycle DRAFT → SENT → RECEIVED.
 * Le web traduit en 400.
 */
public class InvalidSupplierOrderStatusException extends RuntimeException {

  public InvalidSupplierOrderStatusException(String status) {
    super("Unknown supplier order status: " + status);
  }
}
