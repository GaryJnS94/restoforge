package com.restoforge.api.commandes;

public class SupplierOrderNotFoundException extends RuntimeException {

  public SupplierOrderNotFoundException(Long id) {
    super("Supplier order not found with id: " + id);
  }
}
