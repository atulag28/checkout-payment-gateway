package com.checkout.payment.gateway.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.model.BankPaymentRequest;
import com.checkout.payment.gateway.model.BankPaymentResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentGatewayControllerTest {
  @Autowired private MockMvc mvc;
  @MockBean private AcquiringBankClient acquiringBankClient;

  @Test
  void authorizedPaymentIsSentToBankAndCanBeRetrieved() throws Exception {
    when(acquiringBankClient.authorize(any(BankPaymentRequest.class)))
        .thenReturn(new BankPaymentResponse(true, "auth-123"));

    String response = mvc.perform(post("/payment")
            .contentType("application/json")
            .content(validRequest("2222405343248877")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("Authorized"))
        .andExpect(jsonPath("$.cardNumberLastFour").value(8877))
        .andExpect(jsonPath("$.authorizationCode").value("auth-123"))
        .andReturn().getResponse().getContentAsString();

    String id = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
        .readTree(response).get("id").asText();
    mvc.perform(get("/payment/{id}", id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("Authorized"))
        .andExpect(jsonPath("$.currency").value("GBP"))
        .andExpect(jsonPath("$.amount").value(1250));
  }

  @Test
  void declinedPaymentIsStoredAndReturned() throws Exception {
    when(acquiringBankClient.authorize(any(BankPaymentRequest.class)))
        .thenReturn(new BankPaymentResponse(false, ""));

    mvc.perform(post("/v1/payments")
            .contentType("application/json")
            .content(validRequest("2222405343248878")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("Declined"))
        .andExpect(jsonPath("$.authorizationCode").value(nullValue()));
  }

  @Test
  void invalidCardNumberIsRejectedWithoutCallingBank() throws Exception {
    mvc.perform(post("/payment")
            .contentType("application/json")
            .content(validRequest("1234")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.code").value("PAYMENT_REJECTED"));

    verify(acquiringBankClient, never()).authorize(any(BankPaymentRequest.class));
  }

  @Test
  void nonIntegerAmountIsRejectedWithoutCallingBank() throws Exception {
    String request = "{\"card_number\":\"2222405343248877\",\"expiry_month\":12,\"expiry_year\":2099,"
        + "\"currency\":\"GBP\",\"amount\":12.5,\"cvv\":\"123\"}";
    mvc.perform(post("/payment").contentType("application/json").content(request))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));
    verify(acquiringBankClient, never()).authorize(any(BankPaymentRequest.class));
  }

  @Test
  void expiredCardIsRejectedWithoutCallingBank() throws Exception {
    String expired = "{\"card_number\":\"2222405343248877\",\"expiry_month\":1,\"expiry_year\":2000,\"currency\":\"GBP\",\"amount\":100,\"cvv\":\"123\"}";
    mvc.perform(post("/payment").contentType("application/json").content(expired))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));
    verify(acquiringBankClient, never()).authorize(any(BankPaymentRequest.class));
  }

  @Test
  void bankUnavailableIsNotMisrepresentedAsDeclined() throws Exception {
    when(acquiringBankClient.authorize(any(BankPaymentRequest.class)))
        .thenThrow(new com.checkout.payment.gateway.exception.BankUnavailableException("simulated 503"));

    mvc.perform(post("/payment").contentType("application/json")
            .content(validRequest("2222405343248870")))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.status").value("Unknown"))
        .andExpect(jsonPath("$.code").value("ACQUIRER_UNAVAILABLE"));
  }

  @Test
  void unknownPaymentReturns404() throws Exception {
    mvc.perform(get("/payment/{id}", UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PAYMENT_NOT_FOUND"));
  }

  private String validRequest(String cardNumber) {
    return "{\"card_number\":\"" + cardNumber + "\",\"expiry_month\":12,\"expiry_year\":2099," +
        "\"currency\":\"GBP\",\"amount\":1250,\"cvv\":\"123\"}";
  }
}
