package com.checkout.payment.gateway.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The simulator's wire contract. Never persist this object. */
public record BankPaymentRequest(
    @JsonProperty("card_number") String cardNumber,
    @JsonProperty("expiry_date") String expiryDate,
    String currency,
    int amount,
    String cvv) { }
