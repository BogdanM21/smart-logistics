package com.smartlogistics.common;

import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import org.springframework.core.annotation.Order;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
@Order(100) // Feature-specific business exceptions retain their original handlers/codes.
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
  @ExceptionHandler(BusinessException.class)
  public ProblemDetail business(BusinessException e) {
    return problem(e.getStatus(), e.getCode(), e.getMessage());
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ProblemDetail constraints(ConstraintViolationException e) {
    return problem(400, "VALIDATION_FAILED", "Request validation failed");
  }

  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    String code =
        switch (status.value()) {
          case 400 -> "INVALID_INPUT";
          case 404 -> "NOT_FOUND";
          case 405 -> "METHOD_NOT_ALLOWED";
          case 406 -> "NOT_ACCEPTABLE";
          case 415 -> "UNSUPPORTED_MEDIA_TYPE";
          default -> status.is5xxServerError() ? "INTERNAL_ERROR" : "HTTP_ERROR";
        };
    ProblemDetail p =
        problem(
            status.value(),
            code,
            status.is5xxServerError() ? "Unexpected server error" : "Request cannot be processed");
    if (ex instanceof MethodArgumentNotValidException invalid) {
      p.setProperty("code", "VALIDATION_FAILED");
      var fields = new LinkedHashMap<String, String>();
      invalid
          .getBindingResult()
          .getFieldErrors()
          .forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
      p.setProperty("fieldErrors", fields);
    }
    if (ex instanceof HandlerMethodValidationException && status.value() == 400) {
      p.setProperty("code", "VALIDATION_FAILED");
    }
    return super.handleExceptionInternal(ex, p, headers, status, request);
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ProblemDetail stale(OptimisticLockingFailureException e) {
    return problem(409, "VERSION_CONFLICT", "Version changed");
  }

  @ExceptionHandler({TransientDataAccessException.class, DataAccessResourceFailureException.class})
  public ProblemDetail temporary(Exception e) {
    return problem(503, "DATABASE_UNAVAILABLE", "Database temporarily unavailable");
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ProblemDetail integrity(DataIntegrityViolationException e) {
    if (e.getMostSpecificCause() instanceof java.sql.SQLException sql && sql.getErrorCode() == 1062)
      return problem(409, "DUPLICATE_RESOURCE", "A unique value already exists");
    return problem(500, "DATA_INTEGRITY_ERROR", "Data integrity check failed");
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail unexpected(Exception e) {
    return problem(500, "INTERNAL_ERROR", "Unexpected server error");
  }

  public static ProblemDetail problem(int status, String code, String detail) {
    ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);
    p.setProperty("code", code);
    return p;
  }
}
