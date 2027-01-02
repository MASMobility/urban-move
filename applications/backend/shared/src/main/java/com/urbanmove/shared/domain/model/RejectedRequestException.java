package com.urbanmove.shared.domain.model;

public final class RejectedRequestException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final RejectionReason reason;
  private final String code;

  public RejectedRequestException(RejectionReason reason, String code, String message) {
    super(message);
    this.reason = reason;
    this.code = code;
  }

  public RejectionReason reason() {
    return reason;
  }

  public String code() {
    return code;
  }
}
