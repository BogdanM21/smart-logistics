package com.smartlogistics.network.controller;

import com.smartlogistics.common.GlobalExceptionHandler;
import com.smartlogistics.network.exception.*;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

@org.springframework.core.annotation.Order(0)
@RestControllerAdvice
public class NetworkExceptionHandler {
  @ExceptionHandler(DuplicateLocationCodeException.class)
  public ProblemDetail handleDuplicateLocationCodeException(DuplicateLocationCodeException e) {
    return GlobalExceptionHandler.problem(409, "DUPLICATE_LOCATION_CODE", e.getMessage());
  }

  @ExceptionHandler(LocationNotFoundException.class)
  public ProblemDetail handleLocationNotFoundException(LocationNotFoundException e) {
    return GlobalExceptionHandler.problem(404, "LOCATION_NOT_FOUND", e.getMessage());
  }

  @ExceptionHandler(NetworkNotFoundException.class)
  public ProblemDetail handleNetworkNotFoundException(NetworkNotFoundException e) {
    return GlobalExceptionHandler.problem(404, "NETWORK_NOT_FOUND", e.getMessage());
  }
}
