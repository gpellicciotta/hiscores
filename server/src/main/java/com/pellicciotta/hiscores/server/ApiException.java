package com.pellicciotta.hiscores.server;

/**
 * A failure that a route reports to the client as an error body {@code {"status": "error", "code": ..., "message":
 * ..., "details": ...}} with the HTTP status of the exception. The message names the failing field or resource and
 * never holds a stack trace.
 */
public final class ApiException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  private final int status;
  private final String code;
  private final String details;

  /**
   * Creates an exception without details.
   *
   * @param status the HTTP status code
   * @param code the stable error code, such as {@code invalid-body}
   * @param message the human-readable message
   */
  public ApiException(int status, String code, String message) {
    this(status, code, message, null);
  }

  /**
   * Creates an exception.
   *
   * @param status the HTTP status code
   * @param code the stable error code, such as {@code invalid-body}
   * @param message the human-readable message
   * @param details extra explanation, or {@code null}
   */
  public ApiException(int status, String code, String message, String details) {
    super(message);
    this.status = status;
    this.code = code;
    this.details = details;
  }

  /** Returns the HTTP status code. */
  public int status() {
    return status;
  }

  /** Returns the stable error code. */
  public String code() {
    return code;
  }

  /** Returns the extra explanation, or {@code null}. */
  public String details() {
    return details;
  }
}
