package com.checkout.payment.gateway.client;

import com.checkout.payment.gateway.exception.BankUnavailableException;
import com.checkout.payment.gateway.model.BankPaymentRequest;
import com.checkout.payment.gateway.model.BankPaymentResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/** HTTP adapter for the acquiring-bank simulator. */
@Component
public class AcquiringBankClient {
  private final RestTemplate restTemplate;
  private final String bankSimulatorUrl;

  public AcquiringBankClient(RestTemplate restTemplate,
      @Value("${bank.simulator.url:http://localhost:8080/payments}") String bankSimulatorUrl) {
    this.restTemplate = restTemplate;
    this.bankSimulatorUrl = bankSimulatorUrl;
  }

  public BankPaymentResponse authorize(BankPaymentRequest request) {
    try {
      ResponseEntity<BankPaymentResponse> response = restTemplate.postForEntity(
          bankSimulatorUrl, request, BankPaymentResponse.class);
      if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
        throw new BankUnavailableException("Acquiring bank returned an unexpected response");
      }
      return response.getBody();
    } catch (ResourceAccessException ex) {
      throw new BankUnavailableException("Acquiring bank is unavailable or timed out", ex);
    } catch (RestClientException ex) {
      // Includes HTTP 5xx/4xx from the simulator. Do not turn an unknown bank outcome into a decline.
      throw new BankUnavailableException(
          "Unable to obtain a definitive response from the acquiring bank", ex);
    }
  }
}
