package io.github.brckjr.ppmp.domain.service.auth;

/** The actor is authenticated but not allowed to perform the operation (mapped to HTTP 403). */
public class AccessDeniedException extends RuntimeException {
  public AccessDeniedException(String message) {
    super(message);
  }
}
