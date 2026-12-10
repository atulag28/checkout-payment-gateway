package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import java.util.UUID;

/** Immutable response returned after a definitive acquiring-bank decision. */
public record PostPaymentResponse(
    UUID id,
    PaymentStatus status,
    int cardNumberLastFour,
    int expiryMonth,
    int expiryYear,
    String currency,
    int amount,
    String authorizationCode
) { }
