# Checkout.com Payment Gateway Challenge — Java 17

This solution is built directly on the supplied Checkout.com Java starter project. It retains the original Gradle wrapper, Docker Compose configuration and `imposters/bank_simulator.ejs` file.

## Requirements

- JDK 17 (or newer compatible JDK)
- Docker Engine and Docker Compose

## Run the bank simulator

From the project root:

```bash
docker-compose up -d
```

The simulator listens on `http://localhost:8080/payments`. The Mountebank administration port is `2525`. The simulator configuration under `imposters/` is the original supplied file and has not been modified.

## Build and test

Linux/macOS:

```bash
./gradlew clean test
```

Windows:

```bat
gradlew.bat clean test
```

## Run the payment gateway

Linux/macOS:

```bash
./gradlew bootRun
```

Windows:

```bat
gradlew.bat bootRun
```

The gateway listens on `http://localhost:8090`.

Swagger UI: <http://localhost:8090/swagger-ui/index.html>

The bank simulator URL can be overridden with `BANK_SIMULATOR_URL` (default `http://localhost:8080/payments`).

## API

### Create a payment

`POST /payment` (also available as `POST /v1/payments`)

Request:

```json
{
  "card_number": "2222405343248877",
  "expiry_month": 12,
  "expiry_year": 2099,
  "currency": "GBP",
  "amount": 1250,
  "cvv": "123"
}
```

A successful bank interaction returns HTTP `201` with `Authorized` or `Declined` status. `amount` is an integer in the minor currency unit. Supported currencies are deliberately limited to GBP, USD and EUR.

Example response:

```json
{
  "id": "d1c7a9c0-6b63-4bb4-9b2c-4b5a58cbe124",
  "status": "Authorized",
  "cardNumberLastFour": 8877,
  "expiryMonth": 12,
  "expiryYear": 2099,
  "currency": "GBP",
  "amount": 1250,
  "authorizationCode": "bank-generated-code"
}
```

The exact authorization code is generated dynamically by the simulator.

### Retrieve a payment

`GET /payment/{id}` (also available as `GET /v1/payments/{id}`)

Returns the stored payment representation. Unknown IDs return HTTP `404`.

### Rejected requests and bank failures

- Invalid/missing fields and expired cards are rejected with HTTP `400`, status `Rejected`, and validation details. The bank is not called.
- Bank simulator `200` with `authorized: false` is a real `Declined` payment and is stored.
- Bank `503`, network failures, timeouts, or other non-definitive bank responses return HTTP `502` with status `Unknown`. They are **not** converted into `Declined`, and no payment is stored because the bank outcome is unknown.

## Java 17 language features

The API uses Java records for immutable request/response and bank-contract DTOs (`PostPaymentRequest`, `PostPaymentResponse`, `GetPaymentResponse`, `BankPaymentRequest`, `BankPaymentResponse`, and `ErrorResponse`). This removes mutable setter-based DTO boilerplate while retaining Bean Validation on the incoming record components. `PostPaymentRequest.toString()` is explicitly overridden to redact the card number and CVV; do not replace it with an unredacted generated representation. The in-memory repository uses `ConcurrentHashMap`, and validation details use `Stream.toList()` (available since Java 16). No Lombok dependency is required.

## Design decisions and assumptions

1. **One deployable application, clear boundaries.** The exercise asks for one payment gateway and supplies one simulator. The implementation uses controller, service, bank-client boundary, model and repository layers inside one Spring Boot application. Splitting these small responsibilities into independently deployed microservices would add network, deployment and consistency complexity without helping satisfy the stated scope. The boundaries can be extracted later if scale or team ownership requires it.
2. **Validation before bank call.** Bean Validation enforces required fields, card length/digits, month range, currency allow-list, integer amount and CVV shape. The service separately checks that the expiry month/year has not expired. No Luhn check is added because it is not required by the brief and could reject simulator test numbers.
3. **Currency scope.** GBP, USD and EUR are the selected three ISO 4217 currencies. This is an explicit implementation choice; the brief permits no more than three.
4. **Simulator contract.** The merchant API accepts separate expiry month and year. The gateway adapts these to the simulator's `expiry_date` string (`MM/YYYY`) and passes the other required fields using the simulator's snake_case contract.
5. **Outcome mapping.** A definitive simulator authorization response maps to `Authorized`; a definitive `authorized: false` response maps to `Declined`. An unavailable simulator or timeout is an unknown outcome, not a decline. A real system would reconcile unknown outcomes and use processor-supported idempotency/query capabilities before attempting another authorization.
6. **Storage.** The supplied in-memory repository is retained in spirit and made thread-safe with `ConcurrentHashMap`. It is process-local and non-durable by design, as permitted by the assessment.
7. **Sensitive data.** PAN and CVV are used only to make the outbound simulator request. They are not stored in the repository, returned in responses, or included in request `toString()` output. Only the last four digits are retained. A production implementation should use a PCI-compliant card vault/tokenisation provider, strict log redaction, encryption, access controls and a formal PCI DSS programme.
8. **HTTP semantics.** `201` means a payment received a definitive bank decision and was created. `400` means rejected before bank submission. `404` means the payment ID is unknown. `502` means the gateway could not obtain a definitive bank response.
9. **Authentication and idempotency.** Merchant authentication, merchant ownership checks and idempotency keys are important production requirements but are outside the explicit starter challenge contract. They should be added before exposing the service to real merchants. In particular, the gateway must not blindly retry a bank authorization after a timeout because the bank may have processed it.
10. **Concurrency.** The in-memory repository is thread-safe for concurrent requests. It does not provide cross-instance consistency or durability; a production deployment would use a transactional persistent store and a carefully designed idempotency record.

## Tests

The automated controller tests cover authorized and declined payments, retrieval, invalid card rejection without a bank call, expired card rejection, bank unavailability mapping and missing payment IDs. The bank HTTP client is mocked in tests so the test suite does not require Docker.
