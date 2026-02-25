# Item Service with Cassandra, Redis, Token Bucket Rate Limiting, and OAuth2

## Updates

### ✅ **Token Bucket Rate Limiting**
- Replaced sliding window with **Token Bucket algorithm**
- Uses Redis Lua scripts for atomic operations
- More efficient and allows burst traffic

### ✅ **Custom OAuth2 Service**
- Custom OAuth2 authorization server using Spring Security
- User registration and authentication
- JWT token generation
- Client credentials flow

### ✅ **Rate Limiting Before Controller**
- `RateLimitFilter` executes **before** controllers
- Uses `@Order(1)` to run early in filter chain
- Integrated with Spring Security

---

## Architecture

```
Request Flow:
Client Request
    ↓
RateLimitFilter (Token Bucket) ← Redis
    ↓
Spring Security (OAuth2 JWT Validation)
    ↓
Controller
    ↓
Service Layer
    ↓
Cassandra (Write) / Redis Cache (Read)
```

---

## Token Bucket Rate Limiting

### **How It Works:**

1. **Bucket**: Each client has a token bucket in Redis
2. **Tokens**: Bucket contains tokens (max 100 by default)
3. **Refill**: Tokens refill at fixed rate (100 tokens per 60 seconds)
4. **Consumption**: Each request consumes tokens (1 token per request)
5. **Allow/Deny**: Request allowed if tokens available

### **Configuration:**

```yaml
rate-limit:
  max-tokens: 100              # Maximum tokens in bucket
  refill-rate: 100            # Tokens added per refill period
  refill-period-seconds: 60   # Refill period
  tokens-per-request: 1        # Tokens consumed per request
```

### **Advantages over Sliding Window:**

- ✅ **Allows Burst Traffic**: Can use all tokens at once
- ✅ **Smoother Rate Limiting**: More predictable behavior
- ✅ **Atomic Operations**: Lua script ensures consistency
- ✅ **Better Performance**: Single Redis operation

---

## OAuth2 Authentication

### **Endpoints:**

#### **1. Register User**
```http
POST /api/auth/register
Content-Type: application/json

{
  "username": "john_doe",
  "email": "john@example.com",
  "password": "password123"
}
```

#### **2. Get OAuth Token (Client Credentials)**
```http
POST /oauth2/token
Content-Type: application/x-www-form-urlencoded

grant_type=client_credentials&
client_id=item-service-client&
client_secret=item-service-secret&
scope=read write
```

**Response:**
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "token_type": "Bearer",
  "expires_in": 3600,
  "scope": "read write"
}
```

#### **3. Use Token in API Calls**
```http
GET /api/items
Authorization: Bearer {access_token}
```

---

## Rate Limiting Filter

### **Filter Order:**
- Executes **before** Spring Security authentication
- Order: 1 (early in filter chain)
- Checks rate limit using token bucket

### **Client Identification:**
1. **Authenticated Users**: Uses username from OAuth token
2. **Unauthenticated**: Falls back to IP address

### **Response Headers:**
```
X-RateLimit-Limit: 100
X-RateLimit-Remaining: 95
Retry-After: 60
```

### **Rate Limit Exceeded Response:**
```json
{
  "error": "Rate limit exceeded",
  "message": "Too many requests. Please try again later.",
  "remainingTokens": 0,
  "status": 429
}
```

---

## Setup Instructions

### **1. Start Services**

```bash
# Start Cassandra
docker run -d --name cassandra -p 9042:9042 cassandra:latest

# Start Redis
docker run -d --name redis -p 6379:6379 redis:latest
```

### **2. Configure Application**

Update `application.yml`:
```yaml
spring:
  data:
    cassandra:
      contact-points: localhost
      port: 9042
    redis:
      host: localhost
      port: 6379
```

### **3. Run Application**

```bash
mvn spring-boot:run
```

### **4. Register User**

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "username": "testuser",
    "email": "test@example.com",
    "password": "password123"
  }'
```

### **5. Get OAuth Token**

```bash
curl -X POST http://localhost:8080/oauth2/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials&client_id=item-service-client&client_secret=item-service-secret&scope=read write"
```

### **6. Use Token to Access API**

```bash
# Get token first (from step 5)
TOKEN="your_access_token_here"

# Add item (with authentication and rate limiting)
curl -X POST http://localhost:8080/api/items \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Laptop",
    "description": "High-performance laptop",
    "category": "Electronics",
    "price": 999.99,
    "quantity": 50
  }'
```

---

## Token Bucket Algorithm Details

### **Lua Script (Atomic Operation):**

```lua
-- Check time passed since last refill
-- Add tokens based on refill rate
-- Consume tokens for request
-- Return: {allowed (1/0), remaining_tokens}
```

### **Redis Keys:**
- `token_bucket:{identifier}` - Current token count
- `last_refill:{identifier}` - Last refill timestamp

### **Example Flow:**

```
Initial: bucket = 100 tokens
Request 1: Consume 1 token → bucket = 99
Request 2: Consume 1 token → bucket = 98
...
After 60 seconds: Refill 100 tokens → bucket = 100 (capped at max)
```

---

## Security Configuration

### **Filter Chain Order:**

1. **OAuth2 Authorization Server** (Order 1)
   - Handles `/oauth2/token` endpoint
   - Issues JWT tokens

2. **Default Security Filter Chain** (Order 2)
   - Rate limiting filter (before authentication)
   - OAuth2 resource server (JWT validation)
   - API endpoint protection

### **Public Endpoints:**
- `/api/auth/**` - Registration, token info
- `/oauth2/**` - OAuth2 endpoints
- `/.well-known/**` - OIDC discovery
- `/actuator/health` - Health check

### **Protected Endpoints:**
- `/api/items/**` - Requires OAuth2 JWT token

---

## Database Schema

### **Users Table (Cassandra):**
```cql
CREATE TABLE users (
    id UUID PRIMARY KEY,
    username TEXT,
    email TEXT,
    password_hash TEXT,
    enabled BOOLEAN,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);
```

### **OAuth Clients Table (Cassandra):**
```cql
CREATE TABLE oauth_clients (
    id UUID PRIMARY KEY,
    client_id TEXT,
    client_secret_hash TEXT,
    client_name TEXT,
    scopes TEXT,
    grant_types TEXT,
    redirect_uris TEXT,
    enabled BOOLEAN,
    created_at TIMESTAMP
);
```

---

## Complete Example Flow

### **1. Register User:**
```bash
POST /api/auth/register
{
  "username": "john",
  "email": "john@example.com",
  "password": "password123"
}
```

### **2. Get OAuth Token:**
```bash
POST /oauth2/token
grant_type=client_credentials
client_id=item-service-client
client_secret=item-service-secret
```

### **3. Add Item (with Token):**
```bash
POST /api/items
Authorization: Bearer {token}
{
  "name": "Laptop",
  "description": "High-performance laptop",
  "category": "Electronics",
  "price": 999.99,
  "quantity": 50
}
```

**What Happens:**
1. Request hits `RateLimitFilter` (before controller)
2. Token bucket checked in Redis
3. If allowed, request proceeds
4. Spring Security validates JWT token
5. Controller processes request
6. Item saved to Cassandra
7. Cache evicted in Redis

---

## Key Features

✅ **Token Bucket Rate Limiting**: Efficient, allows bursts  
✅ **OAuth2 Authentication**: JWT-based security  
✅ **Filter-Based Rate Limiting**: Before controller execution  
✅ **User Management**: Registration and authentication  
✅ **Cassandra Integration**: Write-heavy operations  
✅ **Redis Caching**: Fast read operations  
✅ **Atomic Operations**: Lua scripts for consistency  

---

*The system now uses token bucket algorithm for rate limiting and custom OAuth2 service for authentication, with rate limiting checked before controllers using a filter.*
