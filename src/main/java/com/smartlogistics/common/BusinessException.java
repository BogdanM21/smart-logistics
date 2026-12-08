package com.smartlogistics.common;

public class BusinessException extends RuntimeException {
  private final int status;
  private final String code;

  public BusinessException(int status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  public int getStatus() {
    return status;
  }

  public String getCode() {
    return code;
  }

  public static BusinessException conflict(String code, String message) {
    return new BusinessException(409, code, message);
  }

  public static BusinessException invalid(String message) {
    return new BusinessException(400, "INVALID_INPUT", message);
  }

  public static BusinessException missing(String resource) {
    return new BusinessException(404, "NOT_FOUND", resource + " not found");
  }
}
