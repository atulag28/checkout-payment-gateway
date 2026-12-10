package com.checkout.payment.gateway.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.io.Serializable;

/** Immutable merchant request. Sensitive fields are deliberately redacted from toString(). */
public record PostPaymentRequest(
    @NotBlank(message = "card_number is required")
    @Pattern(regexp = "^[0-9]{14,19}$", message = "card_number must contain 14 to 19 numeric digits")
    @JsonProperty("card_number")
    String cardNumber,

    @NotNull(message = "expiry_month is required")
    @Min(value = 1, message = "expiry_month must be between 1 and 12")
    @Max(value = 12, message = "expiry_month must be between 1 and 12")
    @JsonProperty("expiry_month")
    Integer expiryMonth,

    @NotNull(message = "expiry_year is required")
    @Min(value = 2000, message = "expiry_year must be a valid year")
    @JsonProperty("expiry_year")
    Integer expiryYear,

    @NotBlank(message = "currency is required")
    @Pattern(regexp = "^(GBP|USD|EUR)$", message = "currency must be one of GBP, USD or EUR")
    String currency,

    @NotNull(message = "amount is required")
    Integer amount,

    @NotBlank(message = "cvv is required")
    @Pattern(regexp = "^[0-9]{3,4}$", message = "cvv must contain 3 to 4 numeric digits")
    String cvv
) implements Serializable {

  @JsonIgnore
  public String expiryDate() {
    if (expiryMonth == null || expiryYear == null) return null;
    return String.format("%02d/%d", expiryMonth, expiryYear);
  }

  @Override
  public String toString() {
    return "PostPaymentRequest[cardNumber=[REDACTED], expiryMonth=" + expiryMonth
        + ", expiryYear=" + expiryYear + ", currency=" + currency
        + ", amount=" + amount + ", cvv=[REDACTED]]";
  }
}
