# LinkFlow — Link Management & Analytics Platform

LinkFlow is a Java Spring Boot application for creating, managing, and tracking shortened URLs. The platform is designed to support users, employees, administrators, and developers.

## Current Features

- **Authentication & Security:** Registration, BCrypt password hashing, session-based authentication, CSRF protection, and role-based authorization.
- **URL Shortening:** Unique six-character short codes, link ownership, MySQL storage, and URL redirects.
- **Click Tracking:** Asynchronous click tracking, HMAC-SHA256 visitor fingerprinting, and Redis-based five-minute deduplication.
- **Click Analytics:** Total recorded clicks, daily clicks over the last 30 days, top five referrers, and latest click timestamps.
- **Resource Authorization:** Owner-only access to link analytics.
- **Exception Handling:** Centralized application exception handling and custom JSON authentication responses.
- **Email Verification:** SMTP integration, six-digit verification codes, BCrypt hashing, five-minute expiration, and verification attempt limits.
- **HTTPS:** TLS encryption for local development.
- **Docker:** Multi-stage builds, Docker Compose, MySQL, Redis, and persistent database storage.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 / 23 | Backend / Docker runtime |
| Spring Boot 4 | Application framework |
| Spring Security 7 | Authentication and authorization |
| Spring Data JPA / Hibernate | Persistence |
| JPQL / SQL | Database queries |
| Jackson | JSON serialization |
| MySQL 8 | Relational database |
| Redis 8 | Click deduplication |
| Maven | Build and dependency management |
| Docker / Compose | Containerization |
| Spring Mail | Email delivery |
| Postman | API interaction |
| JavaScript | Planned frontend |

## Getting Started

### Requirements

- [Docker Desktop](https://www.docker.com/products/docker-desktop/)
- [Git](https://git-scm.com/)
- [Postman](https://www.postman.com/) (optional)
- Java JDK for certificate and HMAC secret generation

### 1. Clone the Repository

```bash
git clone https://github.com/HiandBye-1/LinkFlow.git
cd LinkFlow
```

### 2. Configure Environment Variables

Create a `.env` file in the project root using `.env.example` as a reference:

```dotenv
DB_USERNAME=your-database-username
DB_PASSWORD=your-database-password
KEYSTORE_PASSWORD=your-certificate-password
DB_ROOT_PASSWORD=your-database-root-password

SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=your-email@gmail.com
SMTP_PASSWORD=your-app-password

DB_HOST=localhost
HMAC_SECRET=your-generated-secret
```

Generate an HMAC secret by running:

```bash
java src/main/java/Jar/util/HmacSecretGenerator.java
```

Copy the generated value into `HMAC_SECRET`.

Docker Compose automatically configures the application's database hostname as `database`.

Replace the placeholders with your own values. Never commit `.env`, private keys, or real credentials.

**Email configuration:** The current email verification service contains a development sender address. Ensure that the configured SMTP account is authorized to send from that address, or update the sender address to match your SMTP configuration.

### 3. Configure HTTPS

Create a certificate directory:

```bash
mkdir certs
```

Generate a self-signed PKCS12 certificate using Java's `keytool`:

```bash
keytool -genkeypair -alias localhost -keyalg RSA -keysize 2048 -storetype PKCS12 -keystore certs/localhost.p12 -validity 365 -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1"
```

When prompted, use the same password configured in `KEYSTORE_PASSWORD`.

The certificate is mounted into the application container and used by Spring Boot for HTTPS.

**Note:** This self-signed certificate is intended for local development. Your browser or Postman may display a certificate warning.

### 4. Start LinkFlow

Make sure Docker Desktop is running:

```bash
docker compose up -d --build
```

The application is available at:

```text
https://localhost:8443
```

MySQL initializes `DB.sql` when its data directory is empty. Existing database volumes persist between restarts.

### Docker Services

| Service | Port | Purpose |
|---|---|---|
| Application | 8443 | HTTPS API |
| MySQL | 3307 (host) | Persistent data storage |
| Redis | 6379 (internal) | Click deduplication |

To view application logs:

```bash
docker compose logs -f app
```

To stop the application:

```bash
docker compose down
```

## API Endpoints

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| GET | `/csrf` | Public | Retrieve CSRF token |
| POST | `/user/register` | Public | Register an account |
| POST | `/user/login` | Public | Log in |
| GET | `/user/profile` | Authenticated | View user profile |
| POST | `/user/email/verify-request` | Authenticated | Request email verification |
| POST | `/user/email/verify` | Authenticated | Verify email |
| POST | `/url/shorten` | NORMALUSER | Create shortened URL |
| GET | `/r/{urlCode}` | Public | Redirect and track clicks |
| GET | `/url/{shortUrl}/analytics/summary` | Owner | Retrieve link analytics |
| POST | `/logout` | Session | Log out |

## API Usage Guide

All requests use the following base URL:

```text
https://localhost:8443
```

The following examples use Postman.

For local development, trust the self-signed certificate or temporarily disable SSL certificate verification in Postman. Do not disable certificate verification when interacting with production services.

### 1. Retrieve CSRF Token

```http
GET /csrf
```

**Example response:**

```json
{
    "headerName": "X-CSRF-TOKEN",
    "parameterName": "_csrf",
    "token": "generated-csrf-token"
}
```

Copy the token into the headers of subsequent POST requests:

```http
Content-Type: application/json
X-CSRF-TOKEN: generated-csrf-token
```

Postman must retain the session cookie (`JSESSIONID`) associated with the token.

CSRF protection also applies to registration and login, even though these endpoints are public.

### 2. Register an Account

```http
POST /user/register
```

**Request body:**

```json
{
    "username": "exampleUser",
    "password": "ExamplePassword123!",
    "reenteredPassword": "ExamplePassword123!"
}
```

**Registration requirements:**

- Username must contain between 3 and 20 characters.
- Password must contain at least 15 characters.
- Password must not exceed 72 UTF-8 bytes.
- Username and password must not contain whitespace.
- Both password fields must match.
- Username must not already exist.

**Expected status:** `201 Created`

**Response:**

```text
User registered successfully
```

Passwords are hashed using BCrypt before being stored.

### 3. Log In

```http
POST /user/login
```

**Request body:**

```json
{
    "username": "exampleUser",
    "password": "ExamplePassword123!"
}
```

**Expected status:** `200 OK`

After successful authentication, the security context is stored in the HTTP session.

Postman automatically retains the session cookie when cookie handling is enabled.

LinkFlow currently uses session-based authentication rather than JWT.

Retrieve a fresh CSRF token after logging in before sending additional POST requests.

### 4. View User Profile

```http
GET /user/profile
```

**Requirements:** Authenticated session.

**Expected status:** `200 OK`

**Example response:**

```json
{
    "username": "exampleUser",
    "roles": [
        "ROLE_NORMALUSER"
    ]
}
```

Returns the currently authenticated user's username and roles.

### 5. Request Email Verification

```http
POST /user/email/verify-request
```

**Request body:**

```json
{
    "email": "example@gmail.com"
}
```

**Expected status:** `200 OK`

The application generates a six-digit verification code and sends it to the provided email address.

Verification codes:

- Are hashed using BCrypt before storage.
- Expire after five minutes.
- Allow up to five incorrect verification attempts before subsequent attempts are rejected.
- Are replaced when a new verification code is requested.

A working SMTP configuration is required.

### 6. Verify Email

```http
POST /user/email/verify
```

**Request body:**

```json
{
    "code": "123456"
}
```

Replace `123456` with the verification code received by email.

The code must be submitted as a string containing six digits.

**Expected status:** `200 OK`

After successful verification, the email address is saved to the user's account and the temporary verification record is deleted.

### 7. Create a Shortened URL

```http
POST /url/shorten
```

**Request body:**

```json
{
    "longUrl": "https://example.com"
}
```

**Requirements:**

- Authenticated NORMALUSER account.
- Valid CSRF token.
- Valid HTTP or HTTPS URL.
- Maximum URL length of 2,048 characters.

**Expected status:** `201 Created`

**Example response:**

```json
{
    "longUrl": "https://example.com",
    "shortUrl": "https://localhost:8443/r/7urG5x"
}
```

The server generates a unique six-character short code, associates it with the authenticated user, and stores the URL mapping in MySQL.

### 8. Redirect to the Original URL

```http
GET /r/7urG5x
```

Open the shortened URL in a browser or send a GET request through Postman.

**Expected status:** `302 Found`

**Example response header:**

```http
Location: https://example.com
```

The application redirects the visitor to the original URL and submits click tracking for asynchronous processing.

Repeated visits from the same visitor fingerprint to the same shortened URL within five minutes are deduplicated using Redis.

The visitor fingerprint is generated using HMAC-SHA256 with the visitor's IP address and User-Agent.

Authentication and CSRF tokens are not required for this endpoint.

To inspect the original 302 response in Postman, disable automatic redirect following.

### 9. Retrieve Link Analytics

```http
GET /url/7urG5x/analytics/summary
```

Replace `7urG5x` with your own short code, not the complete shortened URL.

**Requirements:**

- Authenticated session.
- Ownership of the shortened URL.
- No request body.

**Expected status:** `200 OK`

**Example response:**

```json
{
    "summary": {
        "shortUrl": "7urG5x",
        "totalClicks": 1,
        "periodStart": "2026-11-07T23:10:31Z",
        "periodEnd": "2026-12-07T23:10:31Z",
        "latestClickAt": "2026-12-07T22:58:35Z"
    },
    "topReferrers": [
        {
            "clicks": 1,
            "referrer": "Direct / Unknown"
        }
    ],
    "dailyClicks": [
        {
            "date": "2026-12-07",
            "clicks": 1
        }
    ]
}
```

**Analytics metrics:**

| Metric | Description |
|---|---|
| Total clicks | Lifetime recorded clicks |
| Period start | Beginning of the rolling 30-day period |
| Period end | End of the analytics period |
| Latest click | Most recent recorded click timestamp |
| Top referrers | Five most common lifetime referrers |
| Daily clicks | Recorded clicks grouped by date within the last 30 days |

Missing or empty referrers are grouped under `Direct / Unknown`.

Daily analytics use a half-open time range, including the start timestamp and excluding the end timestamp.

Click counts represent recorded events after deduplication rather than every redirect request.

Because click tracking is asynchronous, newly recorded clicks may not appear immediately.

**Example response for a URL without recorded clicks:**

```json
{
    "summary": {
        "shortUrl": "iJcQX1",
        "totalClicks": 0,
        "periodStart": "2026-11-07T23:11:50Z",
        "periodEnd": "2026-12-07T23:11:50Z",
        "latestClickAt": null
    },
    "topReferrers": [],
    "dailyClicks": []
}
```

**Response statuses:**

| Status | Description |
|---|---|
| 200 OK | Analytics retrieved successfully |
| 401 Unauthorized | User is not authenticated |
| 403 Forbidden | User does not own the URL |
| 404 Not Found | Shortened URL does not exist |

### 10. Log Out

```http
POST /logout
```

Include the current session cookie and CSRF token.

No request body is required.

**Expected status:** `204 No Content`

The application invalidates the HTTP session and clears the authentication context.

Retrieve a new CSRF token before logging in again.

## Error Handling

LinkFlow uses structured JSON responses for handled application exceptions and unauthenticated access.

**Example authentication error:**

```json
{
    "status": 401,
    "error": "UNAUTHORIZED",
    "message": "You are not logged in"
}
```

**Example authorization error:**

```json
{
    "status": 403,
    "error": "FORBIDDEN",
    "message": "Please request access from the owner"
}
```

| Status | Description |
|---|---|
| 400 Bad Request | Invalid input, incorrect or expired verification code |
| 401 Unauthorized | Authentication required |
| 403 Forbidden | Insufficient permissions or rejected CSRF request |
| 404 Not Found | Requested resource does not exist |
| 409 Conflict | Duplicate username |
| 429 Too Many Requests | Verification attempt limit exceeded |
| 500 Internal Server Error | Short code generation failure or unexpected server error |
| 503 Service Unavailable | Temporary verification locking failure |

Spring Security handles unauthenticated requests through a custom `AuthenticationEntryPoint`, while application-level exceptions are handled through `GlobalExceptionHandler`.

Some framework-level errors and temporary service failures may use a different response format.

## Architecture

LinkFlow follows a layered architecture within a modular monolith.

- **Controller:** Handles HTTP requests and responses.
- **Service:** Implements business logic and resource authorization.
- **Repository:** Handles database operations through JPA, JPQL, and native SQL.
- **Entity:** Represents persistent database objects.
- **DTO:** Defines API request and response structures.
- **Security:** Handles authentication, authorization, sessions, CSRF, and security responses.
- **Analytics:** Handles asynchronous click tracking, deduplication, and analytics aggregation.

### Click Tracking Flow

```text
Visitor requests shortened URL
              |
      URL mapping retrieved
              |
   Submit asynchronous tracking task
        /                 \
 Redirect response     HMAC-SHA256 fingerprint
                              |
                      Redis deduplication
                              |
                    New event saved to MySQL
```

### Analytics Retrieval Flow

```text
Authenticated request
          |
   Analytics Controller
          |
    Analytics Service
          |
  URL existence verification
          |
   Ownership verification
          |
    Analytics Repository
          |
    Analytics Response DTO
          |
       JSON response
```

## Roadmap

- [x] User registration and authentication.
- [x] Session management and CSRF protection.
- [x] URL shortening and redirection.
- [x] Docker and HTTPS integration.
- [x] Email verification.
- [x] Redis-based click deduplication.
- [x] Asynchronous click tracking.
- [x] Analytics summary endpoint.
- [x] Analytics ownership verification.
- [x] Custom authentication error responses.
- [ ] Individual click history with pagination.
- [ ] Expanded link management functionality.
- [ ] Multi-factor authentication.
- [ ] Employee and support portal.
- [ ] Administrator portal.
- [ ] Developer APIs and API keys.
- [ ] API rate limiting and caching.
- [ ] JavaScript frontend.
- [ ] Monitoring and cloud deployment.

---

**LinkFlow — Build, Manage, and Understand Your Links.**

TY for your interest in the project >:);