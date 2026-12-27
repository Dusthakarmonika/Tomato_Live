# Tomato Live – System Architecture

## 1. Project Overview

Tomato Live is a food ordering and real-time delivery management backend built using Java and Spring Boot.

The system manages customers, restaurants, riders, orders, payments, automatic rider assignment, live order tracking, and AI-powered customer support.

The primary objective is to assign the nearest available rider when an order becomes READY, prevent duplicate order assignments, enforce rider delivery capacity, and provide customers with live order updates.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Programming Language | Java 23 |
| Backend Framework | Spring Boot 4.2.1 |
| API Architecture | REST APIs |
| Authentication | Spring Security, JWT |
| Database | MySQL |
| ORM | Spring Data JPA, Hibernate |
| Geolocation | Redis GEO |
| Asynchronous Processing | Spring @Async |
| Live Tracking | Server-Sent Events (SSE) |
| Payment Verification | HMAC-SHA256 |
| AI Integration | Google Gemini API |
| Build Tool | Maven |
| API Documentation | Swagger / OpenAPI |
| Deployment | Railway |

## 3. High-Level System Architecture

The application follows a layered backend architecture. Client requests are authenticated through Spring Security and JWT before reaching the appropriate business services.

```mermaid
flowchart TD
    C[Customer]
    R[Restaurant]
    D[Rider]
    A[Admin]

    API[Spring Boot REST API]
    SEC[Spring Security and JWT]
    
    AUTH[Authentication Service]
    ORD[Order Management Service]
    RIDER[Rider Management Service]
    DISP[Dispatch Service]
    TRACK[Order Tracking Service]
    PAY[Payment Webhook Service]
    AI[Gemini AI Support Service]

    DB[(MySQL Database)]
    REDIS[(Redis GEO)]

    C --> API
    R --> API
    D --> API
    A --> API

    API --> SEC

    SEC --> AUTH
    SEC --> ORD
    SEC --> RIDER
    SEC --> DISP
    SEC --> TRACK
    SEC --> PAY
    SEC --> AI

    AUTH --> DB
    ORD --> DB
    RIDER --> DB
    DISP --> DB
    DISP --> REDIS
    DISP --> DB
    TRACK --> DB
    PAY --> DB
    AI --> DB
```

## 4. Main Modules

### 4.1 Authentication and Authorization

- User registration and login.
- JWT-based authentication.
- Role-based access control.
- Supported roles:
  - CUSTOMER
  - RIDER
  - RESTAURANT
  - ADMIN
- Protected endpoints validate authenticated user roles and ownership.

### 4.2 Order Management

- Customers can create and retrieve orders.
- Idempotency keys prevent duplicate order creation.
- Restaurants can manage order status.
- Order status transitions:

`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED`

Additional status:

`CANCELLED`

- Successful payment processing is required before the order can be accepted.

### 4.3 Rider Location Management

- Riders can update their current latitude and longitude.
- Redis GEO stores rider geolocation information.
- Rider availability is checked before dispatch.
- Rider location freshness is validated.
- Only riders within the configured 5 km search radius are considered.

### 4.4 Automatic Rider Dispatch

- Dispatch starts when an order becomes READY.
- The system searches for nearby riders using Redis GEO.
- Available riders with fresh locations are considered.
- Rider capacity is checked before creating an offer.
- Offers expire after 30 seconds.
- If an offer expires, the system can try the next eligible rider.
- Database locking protects the assignment process.

### 4.5 Rider Capacity Management

- Each rider has a configured delivery capacity.
- The current default test capacity is 2.
- Active orders are counted before accepting a new offer.
- Rider acceptance checks capacity while holding a database lock.
- A rider cannot exceed the configured active-order capacity.

### 4.6 Live Order Tracking

- Server-Sent Events (SSE) provide real-time server-to-client updates.
- Customers subscribe to their order tracking stream.
- Tracking events can include:
  - Order ID
  - Event type
  - Order status
  - Rider ID
  - Rider latitude and longitude
  - Event timestamp

### 4.7 Payment Webhook Verification

- Payment webhook requests are authenticated using HMAC-SHA256.
- Timestamp validation helps reject stale requests.
- Replay protection prevents repeated processing of the same event.
- Successful payment processing updates payment and order state.
- The actual payment transfer is handled by the payment provider.

### 4.8 AI Customer Support

- Integrates Google Gemini API.
- Provides AI-powered order assistance.
- Supports retrieving order details through the configured tool integration.

## 5. Order Dispatch Flow

The following diagram represents the current sequential rider-offer implementation.

```mermaid
flowchart TD
    A[Order becomes READY]
    B[Start asynchronous dispatch]
    C[Search nearby riders within 5 km]
    D{Eligible rider found?}
    E[Check availability and location freshness]
    F{Capacity available?}
    G[Create rider offer]
    H[Wait up to 30 seconds]
    I{Rider accepts?}
    J[Lock rider and offer records]
    K[Lock order record]
    L{Order still READY and unassigned?}
    M[Assign rider to order]
    N[Publish rider assignment event]
    O[Try next eligible rider]
    P[Keep order READY and unassigned]

    A --> B --> C --> D
    D -- No --> P
    D -- Yes --> E --> F
    F -- No --> O
    F -- Yes --> G --> H --> I
    I -- Yes --> J --> K --> L
    L -- Yes --> M --> N
    L -- No --> P
    I -- No --> O
    O --> C
```

### Dispatch Safety Rules

1. Only READY orders without an assigned rider are eligible.
2. Only available riders with fresh location information are considered.
3. Riders must be within the configured search radius.
4. Rider capacity must not be exceeded.
5. An offer must belong to the rider accepting it.
6. Expired or already accepted offers cannot be accepted again.
7. The order is locked and checked again before assignment.
8. The database assignment is protected against competing acceptance requests.

## 6. Data Model

The application uses MySQL for persistent relational data.

### Main Entities

| Entity | Purpose |
|---|---|
| User | Stores user identity, credentials and role |
| Restaurant | Stores restaurant information |
| Rider | Stores rider availability and delivery capacity |
| Order | Stores customer orders, status, amount and assignment |
| RiderOffer | Stores rider offers, expiration and acceptance status |
| Payment | Stores payment information and processing status |

### Entity Relationships

```mermaid
erDiagram
    USER ||--o{ ORDER : places
    RESTAURANT ||--o{ ORDER : receives
    RIDER ||--o{ RIDER_OFFER : receives
    ORDER ||--o{ RIDER_OFFER : generates
    RIDER ||--o{ ORDER : assigned_to
    ORDER ||--o| PAYMENT : has

    USER {
        bigint id PK
        string name
        string email
        string password
        string role
    }

    RESTAURANT {
        bigint id PK
        string name
        double latitude
        double longitude
    }

    RIDER {
        bigint id PK
        bigint user_id
        boolean available
        int capacity
    }

    ORDER {
        bigint id PK
        bigint customer_id FK
        bigint restaurant_id FK
        bigint rider_id FK
        decimal total
        string status
        datetime created_at
    }

    RIDER_OFFER {
        bigint id PK
        bigint order_id FK
        bigint rider_id FK
        string status
        datetime created_at
        datetime expires_at
    }

    PAYMENT {
        bigint id PK
        bigint order_id FK
        string payment_status
        decimal amount
    }
```

Note: This is a conceptual relationship diagram. Actual database columns and cardinalities should be checked against the entity classes and schema.

## 7. Important Design Decisions and Trade-offs

### MySQL for Persistent Storage

MySQL stores users, orders, restaurants, riders, offers and payments.

**Reason:** Relational storage provides durable data, structured relationships and transaction support.

**Trade-off:** Database contention can increase as concurrent transactions grow.

### Redis GEO for Rider Discovery

Redis GEO is used to search for nearby riders based on their coordinates.

**Reason:** It avoids repeatedly scanning all rider records in MySQL for every dispatch request.

**Trade-off:** Location freshness and consistency between Redis and persistent rider information must be managed.

### Asynchronous Dispatch

Dispatch operations run asynchronously using Spring's `@Async`.

**Reason:** API requests should not wait for the complete rider-offer process.

**Trade-off:** Executor sizing, retries and recovery need careful configuration in a high-traffic environment.

### Pessimistic Database Locking

Database row locks protect critical rider and order acceptance operations.

**Reason:** Prevents overlapping requests from assigning one order to multiple riders or exceeding rider capacity.

**Trade-off:** Locks can increase transaction wait times under high concurrency.

### Server-Sent Events

SSE is used for live order tracking.

**Reason:** Customers need one-way live updates from the server.

**Trade-off:** SSE is not bidirectional like WebSockets, and long-lived connections require connection management.

### HMAC-SHA256 Payment Verification

Webhook signatures are verified using a shared secret.

**Reason:** Ensures that incoming webhook payloads have not been modified and come from a party holding the shared secret.

**Trade-off:** Secure secret management and timestamp/replay validation are essential.

## 8. Scalability Considerations

The target problem statement describes approximately 50,000 orders per day in one city.

The system uses the following design choices to support growth:

- Redis GEO for efficient nearby-rider searches.
- Asynchronous dispatch to avoid blocking API requests.
- Database transactions and locking for assignment safety.
- Indexed relational data for order retrieval.
- SSE for live tracking instead of continuous polling.

50,000 orders per day represents approximately 0.58 orders per second on average. Actual peak traffic can be significantly higher.

The current implementation has not been validated through a 50,000-orders-per-day load test. Horizontal scaling, distributed coordination, monitoring and load testing are future production-hardening requirements.

## 9. Deployment Architecture

The backend is deployed using Railway.

```mermaid
flowchart TD
    CLIENT[API Clients]
    SWAGGER[Swagger UI]
    RAILWAY[Railway Platform]
    APP[Tomato Live Spring Boot Service]
    MYSQL[(Railway MySQL)]
    REDIS[(Railway Redis)]
    GEMINI[Google Gemini API]
    PAYMENT[Payment Webhook Provider]

    CLIENT --> APP
    SWAGGER --> APP
    APP --> MYSQL
    APP --> REDIS
    APP --> GEMINI
    PAYMENT --> APP
```

### Environment Configuration

Sensitive configuration is supplied through environment variables.

Examples:
- Database credentials
- JWT signing secret
- Payment webhook secret
- Redis credentials
- Gemini API key

Refer to `.env.example` for the required configuration variable names.

## 10. Current Limitations

- Dispatch offers riders sequentially rather than broadcasting to multiple riders simultaneously.
- Dynamic delivery ETA calculation requires further implementation and verification.
- High-concurrency behavior requires dedicated automated testing.
- 50,000-orders-per-day throughput has not been load-tested.
- Horizontal scaling and distributed dispatch coordination require further production validation.
- Monitoring, metrics and automated recovery can be expanded.

## 11. Future Improvements

- Dynamic ETA calculation using rider location and route information.
- Improved dispatch retries and recovery.
- Automated concurrency and load testing.
- Distributed coordination for multiple application instances.
- Monitoring, metrics and distributed tracing.
- More comprehensive integration and end-to-end testing.

---

**Project:** Tomato Live

**Backend:** Java 23 and Spring Boot

**Database:** MySQL

**Geolocation:** Redis GEO

**Deployment:** Railway