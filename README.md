# Tomato Live — Real-Time Food Delivery Backend

A real-time food delivery backend built using **Java 23, Spring Boot, MySQL, Redis, and Server-Sent Events (SSE)**.

Tomato Live automates nearby rider discovery and order assignment, prevents duplicate rider assignments, enforces rider delivery capacity, and provides customers with live rider tracking and estimated delivery times.

## Live Application

- **Live Backend:** https://tomatolive-production.up.railway.app/
- **Swagger UI:** https://tomatolive-production.up.railway.app/swagger-ui.html
- **GitHub Repository:** https://github.com/Dusthakarmonika/Tomato_Live

## Problem Statement

A food delivery platform handling a high volume of daily orders needs to assign the nearest available rider as soon as an order is ready.

The system must ensure:

- An order is never assigned to multiple riders.
- Riders never exceed their configured delivery capacity.
- Only nearby, online, recently active riders are considered.
- Rider assignment happens asynchronously.
- Customers receive real-time order and rider-location updates.
- Customers can see an estimated delivery time.

Tomato Live addresses these requirements through Redis geospatial search, asynchronous dispatch, database locking, SSE tracking, and ETA calculation.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 23 | Programming language |
| Spring Boot 4.2.1 | Backend framework |
| Spring Data JPA / Hibernate | Database persistence |
| MySQL | Persistent storage |
| Redis | Geospatial rider discovery |
| Spring Security | Authentication and authorization |
| JWT | Stateless authentication |
| BCrypt | Password hashing |
| Server-Sent Events | Real-time tracking |
| Spring Async | Asynchronous rider dispatch |
| HMAC-SHA256 | Payment webhook verification |
| Google Gemini API | AI-powered customer support |
| Springdoc OpenAPI | API documentation |
| Maven | Build management |
| Railway | Deployment |

## Core Features

### 1. Authentication and Authorization

- Customer, restaurant, rider, and admin roles.
- User registration and login.
- JWT-based authentication.
- Password hashing using BCrypt.
- Role-based endpoint authorization.

### 2. Order Management

- Create and retrieve orders.
- Idempotent order creation using `Idempotency-Key`.
- Order status management.
- Order cancellation support.
- Payment verification before order acceptance.

**Order lifecycle:**

`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED`

`CANCELLED` is also supported.

Customer delivery latitude and longitude are stored with the order.

### 3. Redis-Based Rider Location Management

- Riders submit GPS location updates.
- Redis GEO stores rider coordinates for nearby searches.
- Nearby riders are searched within a 5 km radius.
- Riders are considered eligible only when online and their location was updated within the last 60 seconds.
- MySQL remains the persistent source of application data.

### 4. Asynchronous Rider Dispatch

When an order reaches `READY`, the dispatch service:

1. Searches Redis for nearby riders.
2. Filters riders based on online status and location freshness.
3. Checks available rider capacity.
4. Sends an order offer asynchronously.
5. Gives the rider a 30-second acceptance window.
6. Attempts another eligible rider if an offer expires or is not accepted.

The system also retries unassigned READY orders when rider locations are updated.

### 5. Concurrency and Capacity Control

The system uses database locking during rider offer acceptance.

Before confirming an assignment, it validates:

- Whether the order is still available.
- Whether the offer can still be accepted.
- Whether another rider has already been assigned.
- Whether the rider has remaining capacity.

This protects against conflicting assignments and rider capacity overflow during concurrent requests.

### 6. Real-Time Order Tracking Using SSE

Customers subscribe to the order tracking endpoint:

`GET /api/orders/{id}/track`

The backend publishes real-time events for:

- Order status changes.
- Rider assignment.
- Rider location changes.
- Estimated delivery time.

SSE provides one-way server-to-client communication without requiring customers to repeatedly poll the API.

Riders send their location updates through a REST endpoint.

### 7. ETA Calculation

Tomato Live calculates estimated delivery time using the Haversine formula.

The calculation uses geographical coordinates and an assumed average speed of **20 km/h**.

**When the order is READY:**

`ETA = Rider-to-Restaurant travel time + Restaurant-to-Customer travel time`

**When the order is PICKED_UP:**

`ETA = Rider-to-Customer travel time`

The calculated ETA is rounded up to the next whole minute and included in SSE tracking events.

**Coordinate persistence fix:**

During testing, the ETA initially returned `null` because the customer's delivery coordinates were not being persisted correctly.

I debugged the request DTO, controller, service, entity, and database mapping. I corrected the explicit entity column mappings:

- `deliveryLatitude` → `delivery_latitude`
- `deliveryLongitude` → `delivery_longitude`

I verified the saved coordinates in MySQL and confirmed that the tracking events subsequently returned a calculated ETA.

**Current limitation:** ETA uses straight-line geographical distance and an assumed average speed. It does not currently account for road-network distances or live traffic.

### 8. Payment Webhook Verification

- HMAC-SHA256 signature verification.
- Configurable webhook secret.
- Timestamp validation with a ±300-second tolerance.
- Duplicate webhook event protection.
- Payment amount validation.
- Payment status management.
- Order processing after successful payment verification.

### 9. AI-Powered Customer Support

- Google Gemini API integration.
- Retrieves actual order information through backend tools.
- Supports order-related customer questions.
- Uses backend order data instead of inventing order statuses.

### 10. Evaluator Actor Generation

The project includes an evaluator actor generation endpoint.

It supports creating test riders, restaurants, and customers around a supplied reference location, with configurable rider capacity.

Example request:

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

The evaluator endpoint can be controlled through the `eval.enabled` application property.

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
└── eval/          Evaluator actor generation
```

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register` | Register a user |
| POST | `/api/auth/login` | User login |
| POST | `/api/orders` | Create an order |
| GET | `/api/orders/{id}` | Retrieve order details |
| POST | `/api/orders/{id}/status` | Update order status |
| GET | `/api/orders/{id}/track` | Subscribe to SSE tracking |
| POST | `/api/riders/location` | Update rider location |
| POST | `/api/payments/webhook` | Process payment webhook |
| POST | `/api/support/ask` | Ask AI customer support |
| POST | `/api/eval/actors` | Generate evaluator actors |

Additional rider offer endpoints are documented in Swagger UI.

Protected endpoints require:

```http
Authorization: Bearer <JWT_TOKEN>
```

Order creation requires:

```http
Idempotency-Key: <UNIQUE_KEY>
```

For the complete API specification, use the deployed Swagger UI.

## Local Setup

### Prerequisites

- Java 23
- MySQL 8+
- Redis-compatible server
- Maven

### 1. Clone the repository

```bash
git clone https://github.com/Dusthakarmonika/Tomato_Live.git
cd Tomato_Live/tomato-live
```

### 2. Create the database

```sql
CREATE DATABASE tomato_live;
```

### 3. Configure environment variables

Set the following environment variables before running the application:

| Variable | Purpose |
|---|---|
| `TOMATO_DB_PASSWORD` | MySQL password |
| `PAYMENT_WEBHOOK_SECRET` | Payment webhook verification secret |
| `GEMINI_API_KEY` | Google Gemini API key |

Redis uses `localhost:6379` by default in the local configuration.

Never commit actual passwords, API keys, JWTs, or production secrets.

### 4. Start the application

On Windows:

```powershell
$env:TOMATO_DB_PASSWORD="YOUR_MYSQL_PASSWORD"
$env:PAYMENT_WEBHOOK_SECRET="YOUR_PAYMENT_SECRET"
$env:GEMINI_API_KEY="YOUR_GEMINI_API_KEY"

.\mvnw.cmd spring-boot:run
```

The application runs at:

`http://localhost:8080`

## API Documentation

Swagger UI:

`http://localhost:8080/swagger-ui.html`

OpenAPI specification:

`http://localhost:8080/v3/api-docs`

## Testing and Verification

The deployed application was tested through Swagger and API requests.

Verified functionality includes:

- [x] Registration and login.
- [x] JWT authentication and role-based access.
- [x] Order creation and idempotency.
- [x] Payment webhook signature verification.
- [x] Restaurant order status transitions.
- [x] Rider location updates.
- [x] Redis-based nearby rider discovery.
- [x] Asynchronous rider offer processing.
- [x] Rider offer acceptance.
- [x] Rider capacity validation.
- [x] Prevention of conflicting rider assignments.
- [x] SSE order tracking.
- [x] Real-time rider location events.
- [x] ETA calculation for READY orders.
- [x] Pickup and delivery lifecycle.

The complete order lifecycle was successfully tested through the deployed application.

## Test Accounts

Test users can be registered through the authentication API or generated through the evaluator actor endpoint.

Use the generated JWT tokens for the corresponding roles when testing protected endpoints.

No production credentials or shared passwords are stored in this repository.

## Scalability Considerations and Future Improvements

The system implements several mechanisms intended to support high-volume food delivery operations:

- Redis geospatial search to avoid scanning every rider in MySQL.
- Asynchronous dispatch to avoid blocking order-status requests.
- Database locking to protect concurrent assignments.
- Rider capacity validation.
- SSE for real-time tracking.
- Idempotency to handle retried order requests.

The system has not yet undergone a verified 50,000-orders-per-day load test.

Further production improvements would include:

- Distributed coordination across multiple application instances.
- Message queues for resilient dispatch processing.
- Advanced retry scheduling and backpressure handling.
- Database indexing and query optimization.
- Traffic-aware ETA using road-network routing.
- Automated integration and load testing.
- Monitoring and performance metrics.

## AI Usage Disclosure

AI tools were used as development assistance during the project for:

- Understanding technical concepts and implementation approaches.
- Debugging and resolving development issues.
- Reviewing implementation logic.
- Improving technical documentation.

The application was implemented, deployed, and tested through the development and verification process. AI assistance does not replace the actual implementation and testing of the features.

## Author

**Tomato Live — Real-Time Food Delivery Backend**

Built using Java, Spring Boot, MySQL, Redis, JWT, SSE, and Google Gemini.

GitHub: https://github.com/Dusthakarmonika/Tomato_Live
