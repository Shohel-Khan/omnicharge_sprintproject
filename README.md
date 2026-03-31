# OmniCharge - Mobile Recharge and Utility Payment Platform

A production-grade microservices backend system for mobile recharges and utility payments, built with Spring Boot, Spring Cloud, and Docker.

---

## Table of Contents

1. [What is OmniCharge?](#what-is-omnicharge)
2. [Technology Stack](#technology-stack)
3. [Architecture Overview](#architecture-overview)
4. [Service Communication Flow](#service-communication-flow)
5. [How the Two-Step Payment Works](#how-the-two-step-payment-works)
6. [ER Diagrams](#er-diagrams)
7. [Prerequisites](#prerequisites)
8. [How to Start the Project](#how-to-start-the-project)
9. [Service Ports and URLs](#service-ports-and-urls)
10. [API Endpoints](#api-endpoints)
11. [Complete Test Flows](#complete-test-flows)
12. [How to Check Database Data](#how-to-check-database-data)
13. [SonarQube Code Quality Guide](#sonarqube-code-quality-guide)
14. [Jenkins CI/CD Pipeline Guide](#jenkins-cicd-pipeline-guide)
15. [Key Concepts Explained](#key-concepts-explained)
16. [Unit Testing](#unit-testing)
17. [Troubleshooting](#troubleshooting)
18. [Project Structure](#project-structure)

---

## What is OmniCharge?

OmniCharge is a backend system that simulates how real mobile recharge platforms (like Paytm, PhonePe, Jio.com) work behind the scenes. When you recharge your phone on any app, the backend does the following:

1. Authenticates who you are (JWT tokens)
2. Shows you available operators and plans (Jio, Airtel, etc.)
3. Creates a recharge request
4. Processes payment securely with OTP verification
5. Sends you a confirmation notification

This project implements all of the above using **8 microservices** that communicate with each other.

---

## Technology Stack

| Technology | What it Does | Why We Use It |
|---|---|---|
| **Spring Boot 3.2** | Framework for building each microservice | Industry standard for Java microservices |
| **Spring Cloud Gateway** | Single entry point (API Gateway) for all services | Clients call one URL (port 8080), gateway routes to correct service |
| **Spring Cloud Eureka** | Service Discovery - services find each other by name | No hardcoded IPs; services register themselves automatically |
| **Spring Cloud Config** | Centralized configuration server | Change config in one place, all services pick it up |
| **Spring Cloud OpenFeign** | HTTP client for service-to-service calls | Recharge service calls operator service to validate plans |
| **Spring Security + JWT** | Authentication and authorization | Secures all endpoints; users get a token on login |
| **RabbitMQ** | Message broker for async communication | Payment/recharge services publish notifications without waiting |
| **Redis** | In-memory cache | Operators and recharge history load instantly after first call |
| **PostgreSQL** | Relational database (5 separate databases) | Each service has its own database (database-per-service pattern) |
| **Resilience4J** | Circuit breaker | If operator-service is down, recharge-service fails gracefully |
| **Zipkin + Micrometer** | Distributed tracing | Track a request as it flows through multiple services |
| **Swagger/OpenAPI 3** | Interactive API documentation | Test APIs directly from browser without Postman |
| **SonarQube** | Static code analysis | Finds bugs, vulnerabilities, code smells automatically |
| **Jenkins** | CI/CD pipeline automation | Automates build, test, analysis, and deployment |
| **Docker + Docker Compose** | Containerization | Run entire system with one command |
| **JUnit 5 + Mockito** | Unit testing framework | Tests business logic without starting actual services |

---

## Architecture Overview

```
                         [Client / Swagger UI / Postman]
                                    |
                                    v
                    +-------------------------------+
                    |       API GATEWAY (8080)       |
                    |   Routes requests by URL path  |
                    +-------------------------------+
                         |    |    |    |    |
            +------------+    |    |    |    +-----------+
            |                 |    |    |                |
     +------v------+  +------v--+ | +--v-------+ +-----v--------+
     | User Service|  |Operator | | | Payment  | | Notification |
     |   (8081)    |  |Service  | | | Service  | | Service      |
     |             |  | (8082)  | | |  (8085)  | |   (8084)     |
     +------+------+  +----+---+ | +----+-----+ +------+-------+
            |               |    |      |               ^
            v               v    |      v               |
        [userdb]      [operatordb]|  [paymentdb]        |
                          |      |      |          [RabbitMQ]
                       [Redis]   |      +------------>  |
                                 |                      |
                          +------v------+               |
                          |  Recharge   |               |
                          |  Service    +---------------+
                          |   (8083)    |
                          +------+------+
                                 |
                            [rechargedb]

        Infrastructure: [Eureka 8761] [Config 8888] [Zipkin 9411] [SonarQube 9000]
```

### How Requests Flow Through the System

1. Client sends request to `http://localhost:8080/api/...`
2. API Gateway checks the URL path and routes to the correct service
3. If the endpoint requires authentication, the service validates the JWT token
4. The service processes the request and returns a response
5. For async operations (notifications), the service publishes a message to RabbitMQ
6. Notification service consumes the message and displays it on console

---

## Service Communication Flow

### Synchronous Communication (Feign Client - HTTP)

```
[Recharge Service] ---HTTP GET---> [Operator Service]
       |                                  |
       |  "Give me plan details for       |
       |   planId=1"                      |
       |                                  |
       |  <--- { planName: "Jio 84",     |
       |         price: 299,              |
       |         validityDays: 84 }       |
```

**What**: Recharge service calls operator service directly via HTTP to validate plan details.
**Why**: Before creating a recharge, we must verify the plan exists and get its price.
**How**: Using Spring Cloud OpenFeign which generates HTTP client code from an interface.

### Asynchronous Communication (RabbitMQ - Message Queue)

```
[Payment Service] ---publish---> [RabbitMQ Exchange] ---route---> [Queue] ---consume---> [Notification Service]
[Recharge Service] ---publish--->                                                              |
                                                                                          [Console Output]
                                                                                          [Database Save]
```

**What**: Payment and recharge services publish notification events to RabbitMQ.
**Why**: The payment should not wait for the notification to be sent. If notification fails, the payment is still successful.
**How**: Using Spring AMQP with TopicExchange. All services use the same exchange name and routing key.

---

## How the Two-Step Payment Works

This is the core business flow. Payment is NOT automatic - the user must manually complete it with OTP verification.

```
Step 1: INITIATE RECHARGE                    Step 2: INITIATE PAYMENT
POST /api/recharges/initiate                 POST /api/payments/initiate
  |                                            |
  v                                            v
[Validate plan via Feign]                    [Create PENDING payment]
  |                                            |
  v                                            v
[Save recharge as PENDING]                   [Generate 6-digit OTP using SecureRandom]
  |                                            |
  v                                            v
[Send initiation SMS via RabbitMQ]           [Send OTP SMS via RabbitMQ to console]
  |                                            |
  v                                            v
[Return rechargeId to user]                  [Return paymentId + "OTP sent to mobile"]


Step 3: VERIFY OTP
POST /api/payments/verify-otp
  |
  v
[Check: Is payment PENDING?]
  |
  v
[Check: Is OTP expired? (5 min limit)]
  |
  v
[Check: Does OTP match?]
  |
  v
[Update payment status to SUCCESS]
  |
  v
[Send success SMS via RabbitMQ]
  |
  v
[Return completed payment details]
```

**Where do you get the OTP?**
The OTP is printed in the notification-service container console/logs. When testing, check the logs:
```bash
docker logs -f omnicharge-notification-service
```
You will see output like:
```
------------------------------------------------------------
  OMNICHARGE NOTIFICATION [SMS]
------------------------------------------------------------
  To:       9876543210
  Time:     27-03-2026 18:30:45
  Status:   SENT
  Message:  OmniCharge: Your OTP for UPI payment (TxnId: TXN4A8B2C1D3E5F) is 483921. Valid for 5 minutes. Do not share with anyone.
------------------------------------------------------------
```
Copy the 6-digit OTP (e.g., `483921`) and use it in the verify-otp API call.

---

## ER Diagrams

### User Database (userdb)
```
+--------------------+
|      users         |
+--------------------+
| id (PK, AUTO)      |
| email (UNIQUE)     |
| password (BCrypt)  |
| full_name          |
| mobile_number (UNQ)|
| role (ENUM)        |  -- ROLE_USER or ROLE_ADMIN
| enabled (boolean)  |  -- admin can disable accounts
| created_at         |
| updated_at         |
+--------------------+
```

### Operator Database (operatordb)
```
+------------------+         +---------------------+
|   operators      |         |   recharge_plans    |
+------------------+         +---------------------+
| id (PK, AUTO)    |<-----+  | id (PK, AUTO)       |
| name (UNIQUE)    |      |  | operator_id (FK) ----+
| code             |      |  | plan_name            |
| active (boolean) |      |  | price                |
+------------------+      |  | validity_days        |
                          |  | description          |
                          |  | active (boolean)     |
                          |  +---------------------+
                          |
                     One operator has many plans
```

### Recharge Database (rechargedb)
```
+----------------------+
|     recharges        |
+----------------------+
| id (PK, AUTO)        |
| user_id              |
| mobile_number        |
| operator_id          |
| operator_name        |
| plan_id              |
| plan_name            |
| amount               |
| validity_days        |
| payment_method       |  -- UPI, CREDIT_CARD, DEBIT_CARD, WALLET
| status (ENUM)        |  -- PENDING, SUCCESS, FAILED, CANCELLED
| recharge_date        |
| updated_at           |
+----------------------+
```

### Payment Database (paymentdb)
```
+-------------------------------+
|         payments              |
+-------------------------------+
| id (PK, AUTO)                 |
| transaction_id (UNIQUE)       |  -- TXN + random 12 chars
| user_id                       |
| recharge_id                   |
| amount                        |
| mobile_number                 |
| status (ENUM)                 |  -- PENDING, SUCCESS, FAILED, REFUNDED
| payment_method (ENUM)         |  -- UPI, CREDIT_CARD, DEBIT_CARD, WALLET
| otp (6 digits, cleared after) |
| otp_expiry (5 min from gen)   |
| failure_reason                |
| created_at                    |
| updated_at                    |
+-------------------------------+
```

### Notification Database (notificationdb)
```
+----------------------+
|   notifications      |
+----------------------+
| id (PK, AUTO)        |
| user_id              |
| mobile_number        |
| message              |
| type (ENUM)          |  -- SMS, EMAIL, PUSH
| status (ENUM)        |  -- SENT, FAILED, PENDING
| read_status (bool)   |
| sent_at              |
+----------------------+
```

---

## Prerequisites

Before running the project, you need:

1. **Docker Desktop** - Download from https://www.docker.com/products/docker-desktop/
   - After installing, open Docker Desktop and wait for it to say "Docker Desktop is running"
   - Verify: Open terminal and run `docker --version`

2. **At least 8 GB RAM** - Docker needs memory for 12+ containers

3. **Ports must be free**: 5432, 5672, 6379, 8080-8085, 8761, 8888, 9000, 9411, 15672

--- 

### Step 1: Open PowerShell as Administrator properly
Press Windows key → type PowerShell → Right click → "Run as Administrator"
Then run these one by one:

### Step 2: Kill everything
powershell
```
Stop-Process -Name "Docker Desktop" -Force -ErrorAction SilentlyContinue
Stop-Process -Name "com.docker.backend" -Force -ErrorAction SilentlyContinue
```

### Step 3: Shutdown WSL (this needs admin — should work now)
powershell
```
wsl --shutdown
```

### Step 4: Wait and restart Docker
powershell
```
Start-Sleep -Seconds 5
Start-Process "C:\Program Files\Docker\Docker\Docker Desktop.exe"
```

### Step 5: Wait 2-3 minutes then check

```
Start-Sleep -Seconds 30
docker ps
```

⚠️ **Make sure** the PowerShell title bar says:
```
Administrator: Windows PowerShell
If it doesn't say "Administrator" at the top — it's not running as admin! Close and reopen correctly.
```

---

## How to Start the Project

### Step 1: Open Terminal in Project Folder

powershell
cd C:\Users\eswar\Documents\omnicharge

```

### Step 2: Build and Start Everything

```bash
docker-compose up --build
```

**What this command does:**
- Downloads Docker images for PostgreSQL, RabbitMQ, Redis, Zipkin, SonarQube
- Builds Docker images for all 8 Spring Boot services (compiles Java code inside Docker)
- Creates a Docker network so all containers can talk to each other
- Starts all containers in dependency order (PostgreSQL first, then services)

**First run takes 10-15 minutes** (downloading images + compiling). Subsequent runs take 2-3 minutes.

### Step 3: Wait for Services to Register

Open http://localhost:8761 (Eureka Dashboard) in your browser. Wait until you see all 5 business services registered:
- USER-SERVICE
- OPERATOR-SERVICE
- RECHARGE-SERVICE
- PAYMENT-SERVICE
- NOTIFICATION-SERVICE

This usually takes 2-3 minutes after containers start.

### Step 4: Open Swagger UI

Go to http://localhost:8080/swagger-ui.html to see all APIs.

### Stopping the Project

```bash
docker-compose down
```

### Stopping and Removing All Data (Fresh Start)

```bash
docker-compose down -v
```
The `-v` flag removes database volumes, so next start creates fresh empty databases.

### Viewing Logs for a Specific Service

```bash
# See notification-service logs (to view OTPs and SMS output)
docker logs -f omnicharge-notification-service

# See payment-service logs
docker logs -f omnicharge-payment-service

# See all logs together
docker-compose logs -f
```

### Rebuilding a Single Service (After Code Change)

```bash
docker-compose up --build payment-service
```

---

## Service Ports and URLs

| Service | Port | Swagger UI | Purpose |
|---|---|---|---|
| API Gateway | 8080 | http://localhost:8080/swagger-ui.html | Single entry point for all APIs |
| User Service | 8081 | http://localhost:8081/swagger-ui/index.html | Registration, login, JWT, user management |
| Operator Service | 8082 | http://localhost:8082/swagger-ui/index.html | Telecom operators and recharge plans |
| Recharge Service | 8083 | http://localhost:8083/swagger-ui/index.html | Mobile recharge processing |
| Notification Service | 8084 | http://localhost:8084/swagger-ui/index.html | SMS notifications via RabbitMQ |
| Payment Service | 8085 | http://localhost:8085/swagger-ui/index.html | Two-step OTP payment processing |
| Config Server | 8888 | http://localhost:8888/actuator/health | Centralized configuration |
| Eureka Dashboard | 8761 | http://localhost:8761 | Service discovery dashboard |
| RabbitMQ | 15672 | http://localhost:15672 | Message broker UI (guest/guest) |
| Zipkin | 9411 | http://localhost:9411 | Distributed tracing UI |
| SonarQube | 9000 | http://localhost:9000 | Code quality dashboard (admin/admin) |
| PostgreSQL | 5432 | - | Database (connect via psql or pgAdmin) |
| Redis | 6379 | - | Cache (connect via redis-cli) |

**Important**: Always use port **8080** (API Gateway) for API testing. Direct service ports (8081-8085) bypass the gateway.

---

## API Endpoints

### User Service - 15 Endpoints
| # | Method | Endpoint | Auth | Description |
|---|---|---|---|---|
| 1 | POST | /api/auth/register | Public | Register new user |
| 2 | POST | /api/auth/login | Public | Login and get JWT token |
| 3 | POST | /api/auth/register-first-admin | Public | Create first admin (works only once) |
| 4 | POST | /api/auth/register-admin | ADMIN | Create additional admin |
| 5 | GET | /api/auth/profile | JWT | View own profile |
| 6 | PUT | /api/auth/update-profile | JWT | Update name/mobile |
| 7 | POST | /api/auth/forgot-password | Public | Get password reset token |
| 8 | POST | /api/auth/reset-password | Public | Reset password |
| 9 | PUT | /api/auth/update-password | JWT | Change password (needs current) |
| 10 | GET | /api/auth/users | ADMIN | List all users |
| 11 | GET | /api/auth/users/{id} | ADMIN | Get user by ID |
| 12 | DELETE | /api/auth/users/{id} | ADMIN | Delete user |
| 13 | PUT | /api/auth/users/{id}/toggle-status | ADMIN | Enable/disable user |
| 14 | GET | /api/auth/users/count | ADMIN | Total user count |
| 15 | GET | /api/auth/users/search?email= | ADMIN | Search users by email |

### Operator Service - 15 Endpoints
| # | Method | Endpoint | Auth | Description |
|---|---|---|---|---|
| 1 | GET | /api/operators | Public | List active operators |
| 2 | GET | /api/operators/{id} | Public | Get operator by ID |
| 3 | GET | /api/operators/{id}/plans | Public | Get plans for operator |
| 4 | GET | /api/operators/plans/{planId} | Public | Get single plan |
| 5 | GET | /api/operators/plans | Public | All plans across all operators |
| 6 | POST | /api/operators/add | ADMIN | Add new operator |
| 7 | POST | /api/operators/{id}/plans/add | ADMIN | Add plan to operator |
| 8 | PUT | /api/operators/{id}/update | ADMIN | Update operator details |
| 9 | PUT | /api/operators/plans/{planId}/update | ADMIN | Update plan price/validity |
| 10 | PUT | /api/operators/{id}/activate | ADMIN | Re-activate operator |
| 11 | DELETE | /api/operators/{id}/deactivate | ADMIN | Soft delete (deactivate) |
| 12 | DELETE | /api/operators/{id}/delete | ADMIN | Hard delete |
| 13 | DELETE | /api/operators/plans/{planId}/delete | ADMIN | Delete a plan |
| 14 | GET | /api/operators/search?name= | Public | Search operators by name |
| 15 | GET | /api/operators/count | Public | Active operator count |

### Recharge Service - 13 Endpoints
| # | Method | Endpoint | Auth | Description |
|---|---|---|---|---|
| 1 | POST | /api/recharges/initiate | JWT | Initiate recharge (creates PENDING) |
| 2 | GET | /api/recharges/{id} | JWT | Get recharge by ID |
| 3 | GET | /api/recharges/user/{userId} | JWT | Recharge history (cached in Redis) |
| 4 | GET | /api/recharges/mobile/{mobile} | JWT | Recharges by mobile number |
| 5 | PUT | /api/recharges/{id}/cancel | JWT | Cancel PENDING recharge |
| 6 | PUT | /api/recharges/{id}/status | JWT | Update recharge status |
| 7 | GET | /api/recharges/status/{status} | ADMIN | Filter by status |
| 8 | GET | /api/recharges/operator/{name} | JWT | Filter by operator name |
| 9 | GET | /api/recharges/recent | JWT | Last 10 recharges |
| 10 | GET | /api/recharges | ADMIN | All recharges |
| 11 | DELETE | /api/recharges/{id} | ADMIN | Delete recharge record |
| 12 | GET | /api/recharges/count | ADMIN | Total recharge count |
| 13 | GET | /api/recharges/revenue | ADMIN | Revenue statistics |

### Payment Service - 12 Endpoints
| # | Method | Endpoint | Auth | Description |
|---|---|---|---|---|
| 1 | POST | /api/payments/initiate | JWT | Step 1: Create payment + get OTP |
| 2 | POST | /api/payments/verify-otp | JWT | Step 2: Verify OTP to complete |
| 3 | GET | /api/payments/{id} | JWT | Get payment by ID |
| 4 | GET | /api/payments/user/{userId} | JWT | Payment history |
| 5 | GET | /api/payments/transaction/{txnId} | JWT | Lookup by transaction ID |
| 6 | GET | /api/payments/recharge/{rechargeId} | JWT | Payment for a recharge |
| 7 | GET | /api/payments/status/{status} | ADMIN | Filter by status |
| 8 | GET | /api/payments/method/{method} | ADMIN | Filter by payment method |
| 9 | GET | /api/payments | ADMIN | All payments |
| 10 | DELETE | /api/payments/{id} | ADMIN | Delete payment record |
| 11 | GET | /api/payments/count | ADMIN | Total count |
| 12 | GET | /api/payments/revenue | ADMIN | Revenue statistics |

### Notification Service - 12 Endpoints
| # | Method | Endpoint | Auth | Description |
|---|---|---|---|---|
| 1 | POST | /api/notifications/send | Internal | Send notification (used by RabbitMQ) |
| 2 | GET | /api/notifications/{id} | JWT | Get notification by ID |
| 3 | GET | /api/notifications/user/{userId} | JWT | All notifications for user |
| 4 | GET | /api/notifications/mobile/{mobile} | JWT | By mobile number |
| 5 | GET | /api/notifications/type/{type} | JWT | Filter by type (SMS/EMAIL/PUSH) |
| 6 | GET | /api/notifications/unread/user/{userId} | JWT | Unread notifications |
| 7 | GET | /api/notifications/unread/count/{userId} | JWT | Unread count |
| 8 | PUT | /api/notifications/{id}/mark-read | JWT | Mark as read |
| 9 | DELETE | /api/notifications/{id} | ADMIN | Delete notification |
| 10 | DELETE | /api/notifications/user/{userId}/clear | JWT | Clear all for user |
| 11 | GET | /api/notifications | ADMIN | All notifications |
| 12 | GET | /api/notifications/count | ADMIN | Total count |

**Total: 67 API endpoints across 5 services**

---

## Complete Test Flows

> **How to test**: Use Swagger UI at http://localhost:8080/swagger-ui.html or Postman.
> For endpoints requiring JWT, add header: `Authorization: Bearer YOUR_TOKEN_HERE`

### Flow 1: Create First Admin (Do This First)
```
POST http://localhost:8080/api/auth/register-first-admin
Content-Type: application/json

{
  "fullName": "Admin User",
  "email": "admin@omnicharge.com",
  "password": "admin123",
  "mobileNumber": "9000000001"
}

Expected Response (201):
{
  "success": true,
  "data": {
    "token": "eyJhbGciOi...",    <-- SAVE THIS AS ADMIN_TOKEN
    "userId": 1,
    "role": "ROLE_ADMIN"
  }
}
```

### Flow 2: Register a Normal User
```
POST http://localhost:8080/api/auth/register

{
  "fullName": "Rahul Kumar",
  "email": "rahul@gmail.com",
  "password": "user123",
  "mobileNumber": "9876543210"
}

Expected: 201 with JWT token. SAVE THIS AS USER_TOKEN.
```

### Flow 3: Login
```
POST http://localhost:8080/api/auth/login

{ "email": "rahul@gmail.com", "password": "user123" }

Expected: 200 with fresh JWT token.
```

### Flow 4: Admin Adds Operators (Requires ADMIN_TOKEN)
```
POST http://localhost:8080/api/operators/add?name=Jio&code=JIO
Authorization: Bearer ADMIN_TOKEN
Expected: 201

POST http://localhost:8080/api/operators/add?name=Airtel&code=AIRTEL
Authorization: Bearer ADMIN_TOKEN
Expected: 201
```

### Flow 5: Admin Adds Plans
```
POST http://localhost:8080/api/operators/1/plans/add?planName=Jio Unlimited 84&price=299&validityDays=84&description=Unlimited calls + 2GB/day
Authorization: Bearer ADMIN_TOKEN
Expected: 201

POST http://localhost:8080/api/operators/2/plans/add?planName=Airtel Smart 56&price=479&validityDays=56&description=Unlimited calls + 1.5GB/day
Authorization: Bearer ADMIN_TOKEN
Expected: 201
```

### Flow 6: User Browses Plans (Public - No Token Needed)
```
GET http://localhost:8080/api/operators
GET http://localhost:8080/api/operators/1/plans
GET http://localhost:8080/api/operators/plans

Expected: 200 with operator/plan data
```

### Flow 7: User Initiates Recharge
```
POST http://localhost:8080/api/recharges/initiate
Authorization: Bearer USER_TOKEN

{ "userId": 2, "mobileNumber": "9876543210", "planId": 1, "paymentMethod": "UPI" }

Expected: 201 with status=PENDING. Note the rechargeId (e.g., 1).
Check notification-service logs: docker logs -f omnicharge-notification-service
```

### Flow 8: User Initiates Payment (Gets OTP)
```
POST http://localhost:8080/api/payments/initiate
Authorization: Bearer USER_TOKEN

{ "userId": 2, "rechargeId": 1, "amount": 299, "mobileNumber": "9876543210", "paymentMethod": "UPI" }

Expected: 201 with paymentId and "OTP sent to 9876543210"
CHECK NOTIFICATION SERVICE LOGS to get the 6-digit OTP!
```

### Flow 9: User Completes Payment with OTP
```
POST http://localhost:8080/api/payments/verify-otp
Authorization: Bearer USER_TOKEN

{ "paymentId": 1, "otp": "483921" }    <-- Use actual OTP from logs

Expected: 200 with status=SUCCESS
Notification service console shows payment success SMS.
```

### Flow 10: View Recharge History
```
GET http://localhost:8080/api/recharges/user/2
Authorization: Bearer USER_TOKEN

Expected: 200 with list of recharges
Note: First call = cache MISS (DB query). Second call = cache HIT (from Redis, faster).
```

### Flow 11: View Payment History
```
GET http://localhost:8080/api/payments/user/2
Authorization: Bearer USER_TOKEN
```

### Flow 12: View Notifications
```
GET http://localhost:8080/api/notifications/user/2
Authorization: Bearer USER_TOKEN
Expected: All notifications (recharge initiation, OTP, payment success)
```

### Flow 13: Mark Notification as Read
```
PUT http://localhost:8080/api/notifications/1/mark-read
Authorization: Bearer USER_TOKEN
Expected: readStatus changes to true
```

### Flow 14: Invalid OTP Test
```
POST http://localhost:8080/api/payments/verify-otp
{ "paymentId": 1, "otp": "000000" }

Expected: 400 "Invalid OTP. Please check and try again."
```

### Flow 15: Cancel Pending Recharge
```
POST http://localhost:8080/api/recharges/initiate
{ "userId": 2, "mobileNumber": "9876543210", "planId": 2, "paymentMethod": "WALLET" }

PUT http://localhost:8080/api/recharges/2/cancel
Expected: status changes to CANCELLED
```

### Flow 16: Admin Revenue Dashboard
```
GET http://localhost:8080/api/payments/revenue
Authorization: Bearer ADMIN_TOKEN
Expected: { totalTransactions, totalRevenue, successCount, failedCount, pendingCount }

GET http://localhost:8080/api/recharges/revenue
Authorization: Bearer ADMIN_TOKEN
```

### Flow 17: Admin User Management
```
GET http://localhost:8080/api/auth/users                  -- list all users
GET http://localhost:8080/api/auth/users/2                 -- get specific user
PUT http://localhost:8080/api/auth/users/2/toggle-status   -- disable user
GET http://localhost:8080/api/auth/users/count              -- total count
GET http://localhost:8080/api/auth/users/search?email=rahul -- search
Authorization: Bearer ADMIN_TOKEN
```

### Flow 18: Operator Management
```
PUT http://localhost:8080/api/operators/1/update?name=Reliance Jio&code=RJIO   -- update
DELETE http://localhost:8080/api/operators/1/deactivate                          -- soft delete
PUT http://localhost:8080/api/operators/1/activate                               -- re-activate
Authorization: Bearer ADMIN_TOKEN
```

### Flow 19: Password Management
```
PUT http://localhost:8080/api/auth/update-password
Authorization: Bearer USER_TOKEN
{ "currentPassword": "user123", "newPassword": "newpass123" }
Expected: 200 "Password updated successfully"
```

### Flow 20: Search and Filter
```
GET http://localhost:8080/api/operators/search?name=Jio
GET http://localhost:8080/api/payments/status/SUCCESS    (ADMIN_TOKEN)
GET http://localhost:8080/api/recharges/operator/Jio     (USER_TOKEN)
GET http://localhost:8080/api/notifications/type/SMS     (USER_TOKEN)
```

### Flow 21: Unread Notifications
```
GET http://localhost:8080/api/notifications/unread/user/2       -- unread list
GET http://localhost:8080/api/notifications/unread/count/2      -- unread count
Authorization: Bearer USER_TOKEN
```

### Flow 22: Verify Data in Database
```bash
docker exec -it omnicharge-postgres psql -U postgres -d userdb -c "SELECT id, email, full_name, role, enabled FROM users;"
docker exec -it omnicharge-postgres psql -U postgres -d paymentdb -c "SELECT id, transaction_id, amount, status, payment_method FROM payments;"
docker exec -it omnicharge-postgres psql -U postgres -d notificationdb -c "SELECT id, mobile_number, message, type, read_status FROM notifications;"
```

---

## How to Check Database Data

### Method 1: Docker exec (Recommended)
```bash
docker exec -it omnicharge-postgres psql -U postgres

# Inside psql:
\l                    -- list all databases
\c userdb             -- connect to user database
\dt                   -- list tables
SELECT * FROM users;  -- view all data
\c paymentdb
SELECT * FROM payments;
\q                    -- exit
```

### Method 2: Admin API Endpoints
Every service has endpoints that return all data:
- `GET /api/auth/users` (ADMIN)
- `GET /api/operators` (public)
- `GET /api/recharges` (ADMIN)
- `GET /api/payments` (ADMIN)
- `GET /api/notifications` (ADMIN)

---

## SonarQube Code Quality Guide

### What is SonarQube?
SonarQube is a tool that automatically analyzes your Java source code and finds:
- **Bugs**: Code that will crash or behave incorrectly
- **Vulnerabilities**: Security issues (e.g., using `Random` instead of `SecureRandom` for OTP)
- **Code Smells**: Code that works but is hard to maintain
- **Duplications**: Copy-pasted code blocks
- **Test Coverage**: Percentage of code covered by unit tests

### How to Use SonarQube (Detailed Step by Step)

#### Step 1: Wait for SonarQube to Start
SonarQube starts automatically with `docker-compose up --build`. It takes **2-3 minutes** to fully initialize. You'll know it's ready when you see this in the logs:
```
omnicharge-sonarqube | SonarQube is operational
```

#### Step 2: Open SonarQube Dashboard
Open http://localhost:9000 in your browser.

#### Step 3: Login
- Username: `admin`
- Password: `admin` (default)
- **First-time login**: SonarQube will force you to change the password. Set it to something you'll remember (e.g., `1122`).
- If you already changed it, use your current password.

#### Step 4: Create a Project
After logging in, you'll see the SonarQube dashboard.
1. Click **"Create Project"** button (top-right area) → Select **"Manually"**
2. Fill in the form:
   - **Project display name**: `Omnicharge`
   - **Project key**: `omnicharge`
   - **Main branch name**: `main`
3. Click **"Set Up"**

#### Step 5: Choose Analysis Method — Click "Locally"
After creating the project, you'll see a screen asking:
> *"How do you want to analyze your repository?"*

You'll see these options:
- With Jenkins
- With GitHub Actions
- With Bitbucket Pipelines
- With GitLab CI
- With Azure Pipelines
- Other CI
- **Locally** ← 👉 **CLICK THIS ONE**

> ⚠️ **Do NOT click "With Jenkins"** unless you have a Jenkins server set up. For local development and testing, always choose **"Locally"**.

#### Step 6: Generate a Token
After clicking "Locally", you'll see **Step 1: Provide a token**.
1. You'll see a text field with a label. Type a token name:
   ```
   omnicharge-token
   ```
2. Click the **"Generate"** button
3. A green checkmark ✅ will appear with your token value, like:
   ```
   sqp_85d40eef488534b65b6656e2d5efcc37152fcf47
   ```
4. **⚠️ COPY AND SAVE THIS TOKEN** — you won't be able to see it again after leaving the page!
5. Click **"Continue"**

#### Step 7: Select Build Technology — Click "Maven"
You'll now see **Step 2: Run analysis on your project** asking:
> *"What option best describes your build?"*

Click **"Maven"** (first option). This will reveal the exact command to run.

#### Step 8: Copy and Run the Maven Command
SonarQube will show you the exact command. It looks like this:
```bash
mvn clean verify sonar:sonar \
  -Dsonar.projectKey=omnicharge \
  -Dsonar.host.url=http://localhost:9000 \
  -Dsonar.login=sqp_85d40eef488534b65b6656e2d5efcc37152fcf47
```

You need to run this **inside each service directory** (since each service is a separate Maven project):

```bash
# Open a NEW terminal (keep docker-compose running in the other one)
cd C:\Users\eswar\Documents\omnicharge

# Analyze user-service
cd user-service
mvn clean verify sonar:sonar -Dsonar.projectKey=omnicharge -Dsonar.host.url=http://localhost:9000 -Dsonar.login=YOUR_TOKEN_HERE
cd ..

# Analyze operator-service
cd operator-service
mvn clean verify sonar:sonar -Dsonar.projectKey=omnicharge -Dsonar.host.url=http://localhost:9000 -Dsonar.login=YOUR_TOKEN_HERE
cd ..

# Analyze recharge-service
cd recharge-service
mvn clean verify sonar:sonar -Dsonar.projectKey=omnicharge -Dsonar.host.url=http://localhost:9000 -Dsonar.login=YOUR_TOKEN_HERE
cd ..

# Analyze payment-service
cd payment-service
mvn clean verify sonar:sonar -Dsonar.projectKey=omnicharge -Dsonar.host.url=http://localhost:9000 -Dsonar.login=YOUR_TOKEN_HERE
cd ..

# Analyze notification-service
cd notification-service
mvn clean verify sonar:sonar -Dsonar.projectKey=omnicharge -Dsonar.host.url=http://localhost:9000 -Dsonar.login=YOUR_TOKEN_HERE
cd ..
```

> **Replace `YOUR_TOKEN_HERE`** with the actual token you copied in Step 6.

Each service takes about 1-2 minutes to analyze. You'll see `ANALYSIS SUCCESSFUL` in the terminal when each one completes.

#### Step 9: View Results
Go back to http://localhost:9000 and click on your **Omnicharge** project. The page will automatically show:
- **Overall code quality grade** (A, B, C, D, E)
- **Bugs**: Code that will crash or behave incorrectly
- **Vulnerabilities**: Security issues found
- **Code Smells**: Code that works but is hard to maintain
- **Test Coverage**: Percentage of code covered by your 127 unit tests
- **Duplications**: Copy-pasted code blocks
- **Lines of Code**: Total lines analyzed across all services

### What SonarQube Checks in Our Project
- Using `SecureRandom` instead of `Random` for OTP generation (security)
- Proper exception handling (not swallowing exceptions silently)
- No hardcoded credentials
- No SQL injection vulnerabilities
- Code duplication analysis
- Test coverage from JaCoCo reports (from 127 unit tests)

---

## Jenkins CI/CD Pipeline Guide

### What is Jenkins?
Jenkins is a tool that automates the process of building, testing, and deploying your code. Instead of manually running `mvn clean package` for each service, Jenkins does it automatically whenever code changes.

### What Does Our Pipeline Do?

```
[Code Push] --> [Jenkins Detects Change]
                      |
                      v
              +-------+-------+
              | Stage 1:      |
              | CHECKOUT      |  Pull latest code
              +-------+-------+
                      |
                      v
              +-------+-------+
              | Stage 2:      |
              | BUILD         |  Compile all 5 services (parallel)
              | (parallel)    |  mvn clean package -DskipTests
              +-------+-------+
                      |
                      v
              +-------+-------+
              | Stage 3:      |
              | TEST          |  Run JUnit tests for all services
              | (parallel)    |  mvn test
              +-------+-------+
                      |
                      v
              +-------+-------+
              | Stage 4:      |
              | SONARQUBE     |  Static code analysis
              |               |  mvn sonar:sonar
              +-------+-------+
                      |
                      v
              +-------+-------+
              | Stage 5:      |
              | DOCKER BUILD  |  Build Docker images
              | & DEPLOY      |  docker-compose up -d
              +-------+-------+
```

### How to Set Up Jenkins (For Evaluation)

1. Download Jenkins from https://www.jenkins.io/download/
2. Install and open at http://localhost:8090
3. Create a "Pipeline" job
4. Point it to the `Jenkinsfile` in the project root
5. Add SonarQube credentials under Jenkins > Manage Credentials
6. Run the pipeline

Note: Jenkins is optional for running the project. The project works perfectly with just `docker-compose up --build`.

---

## Key Concepts Explained

### JWT (JSON Web Token) - How Authentication Works
**What**: A token (long string) that proves who you are. Like a digital ID card.
**Why**: In microservices, each service is independent. When you login to user-service and then call payment-service, payment-service needs to know you are authenticated. The JWT token carries your identity.
**How**: User logs in -> user-service creates a JWT with email, role, and expiry -> user sends this JWT in every subsequent request -> each service verifies the JWT using the same secret key.

### Redis Caching
**What**: Stores frequently accessed data in memory (RAM) instead of querying the database every time.
**Why**: Reading from RAM takes microseconds. Reading from PostgreSQL takes milliseconds. For data that does not change often (like operator lists), caching saves significant time.
**How**: First GET /api/operators call hits DB and stores result in Redis. Next call returns from Redis instantly. When admin adds/updates an operator, the cache is automatically cleared (`@CacheEvict`).

### Circuit Breaker (Resilience4J)
**What**: Prevents cascading failures when a service is down.
**Why**: If operator-service crashes, recharge-service would keep sending requests and timing out, making it slow for everyone. Circuit breaker stops trying after 3 failures and returns an error immediately.
**How**: After 3 consecutive failures, circuit "opens" and returns fallback error for 10 seconds. After 10 seconds, it tries one request. If it succeeds, circuit "closes" and normal flow resumes.

### SecureRandom vs Random
**What**: `SecureRandom` uses cryptographic randomness from the OS. `Random` uses a predictable mathematical algorithm.
**Why**: If someone knows the seed of `Random`, they can predict every OTP. `SecureRandom` is unpredictable. SonarQube flags `Random` as a security vulnerability for OTP generation.

### Feign Request Interceptor
**What**: Automatically forwards the JWT token when one service calls another.
**Why**: When recharge-service calls operator-service via Feign, the JWT from the original user request is NOT automatically included. The interceptor grabs it from SecurityContext and attaches it to the outgoing Feign call.

---

## Unit Testing

### What are Unit Tests?
Unit tests verify that individual methods in your service classes work correctly **without starting the actual application**, the database, RabbitMQ, or any external service. They use **Mockito** to create fake (mock) versions of dependencies like repositories, message brokers, and Feign clients.

### Testing Methodology

- **Framework**: JUnit 5 + Mockito (with `@ExtendWith(MockitoExtension.class)`)
- **Mock Maker**: Inline mock-maker for Java 17+ compatibility (mocks final classes, `@Value` fields)
- **Strictness**: `LENIENT` mode to allow shared setUp() stubs across tests
- **Pattern**: AAA (Arrange → Act → Assert) with `@DisplayName` for every test
- **Scope**: Pure unit tests — no Spring context loaded, no database, no network calls

### Test Summary — 127 Total Tests

| Service | Test Class | Tests | Coverage Areas |
|---|---|---|---|
| **User** | `UserServiceTest` | **31** | register (5), login (4), profile (3), updateProfile (3), admin registration (2), password reset/update (5), admin operations (6), utility (3) |
| **Payment** | `PaymentServiceTest` | **25** | initiatePayment (5), verifyOtp (5), query methods (8), delete/revenue/count (7) |
| **Recharge** | `RechargeServiceTest` | **25** | initiateRecharge (5), cancelRecharge (3), updateStatus (3), query methods (8), admin/utility (6) |
| **Operator** | `OperatorServiceTest` | **23** | operator CRUD (8), status toggle (3), plan CRUD (8), search/utility (4) |
| **Notification** | `NotificationServiceTest` | **23** | sendNotification (5), getByUser (3), getByMobile (2), type/status filter (4), read status (4), delete/clear/utility (5) |
| **Total** | **5 test classes** | **127** | All public service methods covered |

### What Each Test Category Covers

#### Happy Path Tests
Verify correct behavior when all inputs are valid. For example:
- User registers with unique email and mobile → JWT token returned
- OTP verified correctly → payment status changes to SUCCESS
- Valid plan ID → recharge created as PENDING

#### Error / Edge Case Tests
Verify that the service fails gracefully with proper exceptions:
- Duplicate email registration → `RuntimeException` (save() never called)
- Invalid OTP → `RuntimeException` (payment status unchanged)
- Expired OTP → sets payment to FAILED before throwing
- Invalid payment method (e.g., "CRYPTO") → `RuntimeException`
- Non-existent entity lookup → `RuntimeException`
- Disabled user login attempt → `RuntimeException`

#### Resilience Tests
Verify service behavior when dependencies fail:
- RabbitMQ down during payment initiation → payment still succeeds (notification logged as warning)
- RabbitMQ down during recharge → recharge still created successfully

#### Side-Effect Verification Tests
Use Mockito's `verify()` to confirm correct interactions:
- Password is encoded before saving (not stored in plaintext)
- Repository `delete()` is called exactly once
- `save()` is never called when validation fails

### Running Tests

```bash
# Run tests for a single service
cd user-service
mvn test

# Run tests for all services (from project root)
for svc in user-service operator-service recharge-service payment-service notification-service; do
  echo "\n=== Testing $svc ==="
  cd $svc && mvn test && cd ..
done

# Run tests with coverage report (JaCoCo)
cd payment-service
mvn clean verify
# Coverage report at: target/site/jacoco/index.html
```

> **Note about Docker builds**: The Dockerfiles use `-Dmaven.test.skip=true` (not `-DskipTests`) to skip test compilation during image builds. This is because JaCoCo's `prepare-agent` phase forces test compilation even with `-DskipTests`. Tests should be run separately via `mvn test` or in the Jenkins CI/CD pipeline.

---

## Troubleshooting

### Docker Build Fails with Test Compilation Error
If you see an error like `cannot find symbol: method processPayment(...)` during `docker-compose up --build`, it means the test code is being compiled even though tests are skipped. This happens because JaCoCo forces test compilation with `-DskipTests`.

**Fix**: All Dockerfiles should use `-Dmaven.test.skip=true` instead of `-DskipTests`:
```dockerfile
# ❌ Wrong — JaCoCo still compiles tests
RUN mvn clean package -DskipTests -B --no-transfer-progress

# ✅ Correct — skips both test compilation AND execution
RUN mvn clean package -Dmaven.test.skip=true -B --no-transfer-progress
```

The difference:
- `-DskipTests` = compiles tests, skips running them (JaCoCo `prepare-agent` still triggers compilation)
- `-Dmaven.test.skip=true` = skips compiling AND running tests (what you want in Docker builds)

### Docker Build Fails (General)
```bash
# Clean everything and rebuild
docker-compose down -v
docker system prune -f
docker-compose up --build
```

### Service Not Showing in Eureka
- Wait 2-3 minutes after startup
- Check logs: `docker logs omnicharge-user-service`
- Common cause: config-server or discovery-server not ready yet

### "Connection refused" Errors
- Services start in dependency order but may need more time
- All services have `restart: on-failure` so they will retry automatically

### RabbitMQ Not Delivering Messages
- Check RabbitMQ UI at http://localhost:15672 (guest/guest)
- Go to Queues tab and check "notification.queue" exists
- Check Exchanges tab and verify "notification.exchange" exists

### OTP Not Appearing in Console
- Run: `docker logs -f omnicharge-notification-service`
- If no output, RabbitMQ might not be ready yet. Wait and retry the payment.

---

## Project Structure

```
omnicharge/
|-- api-gateway/                 # Routes all requests (port 8080)
|-- config-server/               # Centralized config (port 8888)
|-- discovery-server/            # Eureka service registry (port 8761)
|-- user-service/                # Auth + user management (port 8081)
|   |-- src/main/java/.../
|   |   |-- controller/          # REST endpoints
|   |   |-- service/             # Business logic
|   |   |-- repository/          # Database queries
|   |   |-- entity/              # JPA entities (database tables)
|   |   |-- dto/                 # Data Transfer Objects
|   |   |-- security/            # JWT filter, config
|   |   |-- exception/           # Global error handler
|   |   +-- config/              # Swagger config
|   +-- src/test/java/.../       # Unit tests
|-- operator-service/            # Operators + plans (port 8082)
|-- recharge-service/            # Recharge processing (port 8083)
|-- payment-service/             # OTP payment (port 8085)
|-- notification-service/        # SMS via RabbitMQ (port 8084)
|-- docker-compose.yml           # Orchestrates all containers
|-- sonar-project.properties     # SonarQube multi-module config
|-- Jenkinsfile                  # CI/CD pipeline definition
|-- init-db.sh                   # Creates 5 PostgreSQL databases
+-- README.md                    # This file
```
