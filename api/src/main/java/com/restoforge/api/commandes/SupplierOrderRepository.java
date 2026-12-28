package com.restoforge.api.commandes;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SupplierOrderRepository extends JpaRepository<SupplierOrder, Long> {

  /**
   * Charge le fournisseur, les lignes et le produit de chaque ligne :
   * le DTO les lit hors session (open-in-view: false).
   */
  @Override
  @EntityGraph(attributePaths = {"supplier", "lines", "lines.product"})
  Optional<SupplierOrder> findById(Long id);

  @EntityGraph(attributePaths = {"supplier", "lines"})
  List<SupplierOrder> findAllByOrderByCreatedAtDescIdDesc();
}