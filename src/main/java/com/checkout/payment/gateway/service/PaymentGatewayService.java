package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.model.BankPaymentRequest;
import com.checkout.payment.gateway.model.BankPaymentResponse;
import com.checkout.payment.gateway.model.GetPaymentResponse;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.PostPaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {
  private final PaymentsRepository paymentsRepository;
  private final AcquiringBankClient acquiringBankClient;

  public PaymentGatewayService(PaymentsRepository paymentsRepository,
      AcquiringBankClient acquiringBankClient) {
    this.paymentsRepository = paymentsRepository;
    this.acquiringBankClient = acquiringBankClient;
  }

  public GetPaymentResponse getPaymentById(UUID id) {
    PostPaymentResponse payment = paymentsRepository.get(id)
        .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + id));
    return new GetPaymentResponse(payment.id(), payment.status(), payment.cardNumberLastFour(),
        payment.expiryMonth(), payment.expiryYear(), payment.currency(), payment.amount());
  }

  public PostPaymentResponse processPayment(PostPaymentRequest request) {
    validateExpiry(request);

    BankPaymentRequest bankRequest = new BankPaymentRequest(
        request.cardNumber(), request.expiryDate(), request.currency(),
        request.amount(), request.cvv());
    BankPaymentResponse bankResponse = acquiringBankClient.authorize(bankRequest);

    PostPaymentResponse payment = new PostPaymentResponse(
        UUID.randomUUID(),
        bankResponse.authorized() ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED,
        Integer.parseInt(request.cardNumber().substring(request.cardNumber().length() - 4)),
        request.expiryMonth(),
        request.expiryYear(),
        request.currency(),
        request.amount(),
        bankResponse.authorized() ? bankResponse.authorizationCode() : null);

    // Persist only the response-safe representation: no PAN and no CVV.
    paymentsRepository.add(payment);
    return payment;
  }

  private void validateExpiry(PostPaymentRequest request) {
    YearMonth expiry = YearMonth.of(request.expiryYear(), request.expiryMonth());
    if (!expiry.isAfter(YearMonth.now())) {
      throw new IllegalArgumentException("Card expiry date must be in the future");
    }
  }
}
