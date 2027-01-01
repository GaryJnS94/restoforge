package com.restoforge.api.common;

import com.restoforge.api.commandes.DuplicateProductInSupplierOrderException;
import com.restoforge.api.commandes.EmptySupplierOrderException;
import com.restoforge.api.commandes.InvalidSupplierOrderStatusException;
import com.restoforge.api.commandes.InvalidSupplierOrderStatusTransitionException;
import com.restoforge.api.commandes.ProductNotFromSupplierException;
import com.restoforge.api.commandes.SupplierOrderNotFoundException;
import com.restoforge.api.stock.product.ProductNotFoundException;
import com.restoforge.api.stock.product.ProductNotFoundInRequestException;
import com.restoforge.api.stock.product.ProductReferencedException;
import com.restoforge.api.stock.supplier.SupplierNotFoundException;
import com.restoforge.api.stock.supplier.SupplierNotFoundInRequestException;
import com.restoforge.api.stock.supplier.SupplierReferencedException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(ProductNotFoundException.class)
  public ProblemDetail handleProductNotFound(ProductNotFoundException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
  }

  @ExceptionHandler(SupplierNotFoundException.class)
  public ProblemDetail handleSupplierNotFound(SupplierNotFoundException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
  }

  @ExceptionHandler(SupplierOrderNotFoundException.class)
  public ProblemDetail handleSupplierOrderNotFound(SupplierOrderNotFoundException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
  }

  @ExceptionHandler(SupplierNotFoundInRequestException.class)
  public ProblemDetail handleSupplierNotFoundInRequest(SupplierNotFoundInRequestException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
  }

  @ExceptionHandler(ProductNotFoundInRequestException.class)
  public ProblemDetail handleProductNotFoundInRequest(ProductNotFoundInRequestException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
  }

  @ExceptionHandler(ProductNotFromSupplierException.class)
  public ProblemDetail handleProductNotFromSupplier(ProductNotFromSupplierException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
  }

  @ExceptionHandler(DuplicateProductInSupplierOrderException.class)
  public ProblemDetail handleDuplicateProductInSupplierOrder(
      DuplicateProductInSupplierOrderException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
  }

  @ExceptionHandler(InvalidSupplierOrderStatusTransitionException.class)
  public ProblemDetail handleInvalidSupplierOrderStatusTransition(
      InvalidSupplierOrderStatusTransitionException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
  }

  @ExceptionHandler(EmptySupplierOrderException.class)
  public ProblemDetail handleEmptySupplierOrder(EmptySupplierOrderException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
  }

  @ExceptionHandler(InvalidSupplierOrderStatusException.class)
  public ProblemDetail handleInvalidSupplierOrderStatus(InvalidSupplierOrderStatusException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
  }

  @ExceptionHandler(ProductReferencedException.class)
  public ProblemDetail handleProductReferenced(ProductReferencedException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
  }

  @ExceptionHandler(SupplierReferencedException.class)
  public ProblemDetail handleSupplierReferenced(SupplierReferencedException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
    String detail = ex.getBindingResult().getFieldErrors().stream()
        .map(error -> error.getField() + ": " + error.getDefaultMessage())
        .findFirst()
        .orElse("Validation failed");
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ProblemDetail handleUnreadableJson(HttpMessageNotReadableException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed JSON request");
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ProblemDetail handleOptimisticLock(OptimisticLockingFailureException ex) {
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.CONFLICT, "Supplier order was modified concurrently");
  }
}