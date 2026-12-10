package com.checkout.payment.gateway.model;

import java.util.List;

/** Immutable, consistently shaped API error payload. */
public record ErrorResponse(String status, String code, String message, List<String> details) {
  public ErrorResponse {
    details = details == null ? List.of() : List.copyOf(details);
  }

  public ErrorResponse(String message) {
    this("Rejected", "PAYMENT_REJECTED", message, List.of());
  }
}
