package com.checkout.payment.gateway.exception;

/** Retained as a named application exception for compatibility with the starter project. */
public class EventProcessingException extends RuntimeException {
  public EventProcessingException(String message) { super(message); }
}
