# Item Service with Cassandra and Redis

A Spring Boot service optimized for heavy write operations using Cassandra and rate limiting/caching with Redis.

## Architecture

- **Cassandra**: Primary database for write-heavy item operations
- **Redis**: 
  - Rate limiting for API endpoints
  - Caching for item data (read operations)

## Features

- **Heavy Write Operations**: Optimized for adding items to Cassandra
- **Small Read Operations**: Cached in Redis for fast retrieval
- **Rate Limiting**: Per-IP rate limiting using Redis
- **Item Caching**: Redis cache for frequently accessed items
- **RESTful API**: Full CRUD operations for items
- **Parameter Versioning**: Items support 10 parameters (param1 to param10) with automatic versioning - only latest versions are retrieved

## Prerequisites

- Java 17+
- Maven 3.6+
- Apache Cassandra 4.0+
- Redis 6.0+

## Setup

### 1. Start Cassandra

```bash
# Using Docker
docker run -d --name cassandra -p 9042:9042 cassandra:latest

# Or install locally and start
cassandra
```

### 2. Start Redis

```bash
# Using Docker
docker run -d --name redis -p 6379:6379 redis:latest

# Or install locally and start
redis-server
```

### 3. Configuration

Update `application.yml` with your connection details:

```yaml
spring:
  data:
    cassandra:
      contact-points: localhost
      port: 9042
      keyspace-name: item_keyspace
    redis:
      host: localhost
      port: 6379
```

### 4. Run the Application

```bash
mvn spring-boot:run
```

## API Endpoints

### Add Item (Write-Heavy)

```http
POST /api/items
Content-Type: application/json

{
  "name": "Laptop",
  "description": "High-performance laptop",
  "category": "Electronics",
  "price": 999.99,
  "quantity": 50,
  "parameters": {
    "param1": "value1",
    "param2": "value2",
    "param3": "value3",
    "param4": "value4",
    "param5": "value5",
    "param6": "value6",
    "param7": "value7",
    "param8": "value8",
    "param9": "value9",
    "param10": "value10"
  }
}
```

**Response:**
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Laptop",
  "description": "High-performance laptop",
  "category": "Electronics",
  "price": 999.99,
  "quantity": 50,
  "createdAt": "2024-01-15T10:00:00",
  "updatedAt": "2024-01-15T10:00:00",
  "parameters": {
    "param1": {
      "value": "value1",
      "version": 1,
      "updatedAt": "2024-01-15T10:00:00"
    },
    "param2": {
      "value": "value2",
      "version": 1,
      "updatedAt": "2024-01-15T10:00:00"
    },
    ...
    "param10": {
      "value": "value10",
      "version": 1,
      "updatedAt": "2024-01-15T10:00:00"
    }
  }
}
```

**Note**: Items support 10 parameters (param1 to param10). Each parameter can have multiple versions, but only the latest version is returned.

### Get Item by ID (Cached Read)

```http
GET /api/items/{id}
```

- First request: Fetches from Cassandra and caches in Redis
- Subsequent requests: Served from Redis cache (fast)

### Get Items by Category

```http
GET /api/items/category/{category}
```

### Get All Items

```http
GET /api/items
```

### Update Item

```http
PUT /api/items/{id}
Content-Type: application/json

{
  "name": "Updated Laptop",
  "description": "Updated description",
  "category": "Electronics",
  "price": 1099.99,
  "quantity": 45,
  "parameters": {
    "param1": "new-value1",
    "param2": "value2"
  }
}
```

**Note**: When updating parameters, only changed parameters create new versions. Unchanged parameters don't create new versions.

### Delete Item

```http
DELETE /api/items/{id}
```

### Rate Limit Status

```http
GET /api/items/rate-limit/status
```

## Rate Limiting

### Configuration

```yaml
rate-limit:
  requests-per-minute: 100  # Per IP address
  requests-per-hour: 1000
  window-size-seconds: 60
```

### How It Works

1. **Per-Minute Limit**: Tracks requests per IP in 60-second windows
2. **Per-Hour Limit**: Tracks total requests per IP in 1-hour windows
3. **Redis Storage**: Uses Redis for fast counter operations
4. **Automatic Expiry**: Counters expire automatically after window

### Rate Limit Response

When rate limit is exceeded:

```json
{
  "error": "Rate limit exceeded",
  "remainingRequests": 0
}
```

HTTP Status: `429 Too Many Requests`

## Caching Strategy

### Item Cache

- **Cache Key**: `items::{itemId}`
- **TTL**: 1 hour (configurable)
- **Cache on Read**: Items are cached when fetched
- **Cache Eviction**: Cache is cleared when item is updated/deleted

### Cache Annotations

```java
@Cacheable(value = "items", key = "#id")  // Cache on read
@CacheEvict(value = "items", key = "#id") // Clear cache on write
```

## Database Schema

### Cassandra Keyspace

```cql
CREATE KEYSPACE item_keyspace
WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};
```

### Items Table

```cql
CREATE TABLE items (
    id UUID PRIMARY KEY,
    name TEXT,
    description TEXT,
    category TEXT,
    price DOUBLE,
    quantity INT,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);
```

### Item Parameters Table (Versioned)

```cql
CREATE TABLE item_parameters (
    item_id UUID,
    parameter_name TEXT,  -- param1, param2, ..., param10
    version INT,
    parameter_value TEXT,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    PRIMARY KEY ((item_id, parameter_name), version)
) WITH CLUSTERING ORDER BY (version DESC);
```

**Key Points:**
- Each item can have 10 parameters (param1 to param10)
- Each parameter can have multiple versions
- Only the latest version (highest version number) is retrieved
- Version is automatically incremented when parameter value changes

### Indexes

- `idx_items_category`: For filtering by category
- `idx_items_name`: For searching by name
- `idx_item_params_item_id`: For finding all parameters of an item

## Performance Considerations

### Write Operations (Cassandra)

- **Optimized for Writes**: Cassandra excels at high-write throughput
- **No Transactions**: Cassandra doesn't support ACID transactions (eventual consistency)
- **Batch Writes**: Consider batching for bulk operations

### Read Operations (Redis Cache)

- **Cache Hit**: Sub-millisecond response time
- **Cache Miss**: Falls back to Cassandra (still fast)
- **Cache Warming**: Frequently accessed items stay in cache

### Rate Limiting (Redis)

- **Atomic Operations**: Uses Redis atomic increment
- **Low Latency**: Redis operations are very fast
- **Scalable**: Can handle millions of requests per second

## Example Usage

### Add Multiple Items (Write-Heavy)

```bash
# Add item 1
curl -X POST http://localhost:8080/api/items \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Laptop",
    "description": "High-performance laptop",
    "category": "Electronics",
    "price": 999.99,
    "quantity": 50
  }'

# Add item 2
curl -X POST http://localhost:8080/api/items \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Mouse",
    "description": "Wireless mouse",
    "category": "Electronics",
    "price": 29.99,
    "quantity": 100
  }'
```

### Read Item (Cached)

```bash
# First request - from Cassandra, cached in Redis
curl http://localhost:8080/api/items/{id}

# Second request - from Redis cache (much faster)
curl http://localhost:8080/api/items/{id}
```

### Check Rate Limit

```bash
curl http://localhost:8080/api/items/rate-limit/status
```

## Monitoring

### Redis Metrics

Monitor Redis for:
- Cache hit/miss rates
- Rate limit counter values
- Memory usage
- Connection pool stats

### Cassandra Metrics

Monitor Cassandra for:
- Write throughput
- Read latency
- Compaction status
- Node health

## Error Handling

- **Rate Limit Exceeded**: Returns 429 with remaining request count
- **Item Not Found**: Returns 404
- **Validation Errors**: Returns 400 with error details
- **Server Errors**: Returns 500 with error message

## Parameter Versioning

### Overview

Items support **10 parameters** (param1 to param10) with automatic versioning:
- Each parameter can have multiple versions
- Only the **latest version** is retrieved when fetching items
- New versions are created only when parameter values change
- Version numbers are auto-incremented (1, 2, 3, ...)

### How It Works

1. **Adding Item**: All parameters saved with version 1
2. **Updating Item**: Only changed parameters create new versions
3. **Retrieving Item**: Latest version of each parameter is returned

### Example

```
Initial State:
- param1 = "value1" (version 1)
- param2 = "value2" (version 1)

After Update (param1 changed):
- param1 = "new-value1" (version 2) ← Latest
- param2 = "value2" (version 1) ← Latest (unchanged)

API Response returns only latest versions:
{
  "parameters": {
    "param1": {"value": "new-value1", "version": 2},
    "param2": {"value": "value2", "version": 1}
  }
}
```

See `PARAMETER-VERSIONING-GUIDE.md` for detailed documentation.

## Best Practices

1. **Write-Heavy Workloads**: Use Cassandra for high-throughput writes
2. **Frequent Reads**: Cache frequently accessed items in Redis
3. **Rate Limiting**: Protect APIs from abuse
4. **Cache Invalidation**: Clear cache on updates/deletes
5. **Monitoring**: Track cache hit rates and rate limit effectiveness
6. **Parameter Updates**: Only update parameters that actually changed to minimize version creation

## Future Enhancements

- Distributed rate limiting across multiple instances
- Cache warming strategies
- Batch write operations
- Advanced caching strategies (write-through, write-behind)
- Metrics and monitoring integration
- Circuit breaker pattern for resilience
