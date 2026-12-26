# Tomato Live – Real-Time Food Delivery Backend

A Spring Boot backend for a real-time food delivery platform featuring customer authentication, order management, live rider tracking, asynchronous rider dispatch, payment verification, and AI-powered customer support.

## Tech Stack

- **Backend:** Java 23, Spring Boot 4.2.1
- **Database:** MySQL
- **Caching & Geospatial Search:** Redis
- **Security:** Spring Security, JWT, BCrypt
- **Real-time Communication:** Server-Sent Events (SSE)
- **Async Processing:** Spring Async
- **Payment Security:** HMAC-SHA256
- **AI Integration:** Google Gemini API
- **API Documentation:** Springdoc OpenAPI / Swagger UI
- **Build Tool:** Maven

## Core Features

### 1. Authentication and Authorization
- Customer, restaurant, rider, and admin roles.
- Customer registration and login.
- JWT-based authentication.
- Password hashing using BCrypt.
- Role-based API access.

### 2. Order Management
- Create and retrieve orders.
- Idempotent order creation using `Idempotency-Key`.
- Order status management.
- Order lifecycle:

`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED`

- Order cancellation support.
- Payment verification before order acceptance.

### 3. Rider Location Tracking
- Rider GPS location updates.
- Redis GEO-based nearby rider discovery.
- Riders are considered offline after 60 seconds without location updates.

### 4. Asynchronous Rider Dispatch
- Dispatch runs asynchronously.
- Finds available riders within a 5 km radius.
- Sends rider offers with a 30-second acceptance window.
- Supports rider capacity management.
- Prevents conflicting rider assignments through database locking.

### 5. Real-Time Order Tracking
- Server-Sent Events (SSE).
- Real-time order status updates.
- Rider assignment events.
- Rider location updates.

### 6. Payment Webhook
- HMAC-SHA256 signature verification.
- Timestamp validation.
- Duplicate webhook event handling.
- Payment amount validation.
- Payment status management.

### 7. AI Customer Support
- Integrated with Google Gemini.
- Retrieves actual order information through backend tools.
- Answers order-related customer questions.
- Uses real order data rather than inventing order status.

## Project Architecture

```text
src/main/java/com/tomato/tomato_live/
│
├── auth/          Authentication and registration
├── config/        Application configuration
├── security/      JWT and security configuration
├── user/          User entities and repositories
├── restaurant/    Restaurant management
├── order/         Order management and tracking
├── rider/         Rider location and availability
├── dispatch/      Asynchronous rider dispatch
├── payment/       Payment webhook processing
├── support/       Gemini AI customer support
└── eval/          Evaluator actor endpoint
```

## Prerequisites

- Java 23
- MySQL 8+
- Redis-compatible server
- Maven (or included Maven Wrapper)
- Google Gemini API key

## Database Setup

Create the MySQL database:

```sql
CREATE DATABASE tomato_live;
```

Configure your database credentials through environment variables.

## Environment Variables

Configure these variables before starting the application:

| Variable | Purpose |
|---|---|
| `TOMATO_DB_PASSWORD` | MySQL password |
| `PAYMENT_WEBHOOK_SECRET` | Payment webhook secret |
| `GEMINI_API_KEY` | Google Gemini API key |

The application uses Redis on `localhost:6379` by default.

Never commit actual API keys, database passwords, or production secrets to GitHub.

## Running the Application

Clone the repository:

```bash
git clone <YOUR_GITHUB_REPOSITORY_URL>
cd tomato-live
```

Set environment variables in PowerShell:

```powershell
$env:TOMATO_DB_PASSWORD="YOUR_MYSQL_PASSWORD"
$env:PAYMENT_WEBHOOK_SECRET="YOUR_PAYMENT_SECRET"
$env:GEMINI_API_KEY="YOUR_GEMINI_API_KEY"
```

Start the application:

```powershell
.\mvnw.cmd spring-boot:run
```

The application runs at:

`http://localhost:8080`

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register` | Register a customer |
| POST | `/api/auth/login` | Login |
| POST | `/api/orders` | Create an order |
| GET | `/api/orders/{id}` | Retrieve order details |
| POST | `/api/orders/{id}/status` | Update order status |
| GET | `/api/orders/{id}/track` | Subscribe to SSE tracking |
| POST | `/api/riders/{id}/location` | Update rider location |
| GET | `/api/riders/{id}/offers` | Retrieve rider offers |
| POST | `/api/riders/{id}/offers/{offerId}/accept` | Accept rider offer |
| POST | `/api/payments/webhook` | Process payment webhook |
| POST | `/api/support/ask` | Ask AI customer support |
| POST | `/api/eval/actors` | Create evaluator actors |

Protected endpoints require:

```text
Authorization: Bearer <JWT_TOKEN>
```

Order creation requires:

```text
Idempotency-Key: <UNIQUE_KEY>
```

## API Documentation

Swagger UI:

`http://localhost:8080/swagger-ui.html`

OpenAPI specification:

`http://localhost:8080/v3/api-docs`

## Evaluator Actor Creation

The evaluator endpoint accepts:

```json
{
  "riders": 1,
  "restaurants": 1,
  "customers": 1,
  "near": {
    "lat": 15.8281,
    "lng": 78.0373
  },
  "rider_capacity": 2
}
```

The endpoint can be enabled or disabled using the `eval.enabled` application property.

## Payment Webhook

The payment webhook verifies incoming requests using HMAC-SHA256.

Expected request body:

```json
{
  "id": "evt_test_001",
  "type": "payment.succeeded",
  "data": {
    "order_id": 1,
    "amount": 500.00
  }
}
```

The request must include a valid `X-Signature` header.

## Real-Time Tracking

The tracking endpoint uses Server-Sent Events:

```text
GET /api/orders/{id}/track
```

It publishes order status, rider assignment, and rider location events.

## Future Improvements

- Persistent message queue for dispatch.
- Distributed event handling.
- Improved dispatch retry and concurrency handling.
- Enhanced ETA calculation.
- Production payment gateway integration.
- Expanded automated integration testing.

## Author

**Tomato Live – Real-Time Food Delivery Backend**

Built using Java, Spring Boot, MySQL, Redis, and Google Gemini.