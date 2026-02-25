# Item Parameters with Versioning - Implementation Guide

## Overview

Items now support **10 parameters** (param1 to param10) with **versioning**. The system automatically retrieves only the **latest version** of each parameter.

---

## Database Schema

### **Item Parameters Table:**

```cql
CREATE TABLE item_parameters (
    item_id UUID,              -- Partition key (part 1)
    parameter_name TEXT,        -- Partition key (part 2) - param1 to param10
    version INT,                -- Clustering key (DESC order)
    parameter_value TEXT,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    PRIMARY KEY ((item_id, parameter_name), version)
) WITH CLUSTERING ORDER BY (version DESC);
```

**Key Points:**
- **Composite Partition Key**: `(item_id, parameter_name)`
- **Clustering Key**: `version` (DESC order - latest first)
- **Result**: When querying by item_id and parameter_name, results are ordered by version DESC

---

## How Latest Version is Retrieved

### **Method 1: Using LIMIT 1 (Recommended)**

```java
@Query("SELECT * FROM item_parameters WHERE item_id = ?0 AND parameter_name = ?1 LIMIT 1")
ItemParameter findLatestByItemIdAndParameterName(UUID itemId, String parameterName);
```

**Why this works:**
- Cassandra returns results ordered by clustering key (version DESC)
- `LIMIT 1` returns the first (latest) version
- **Most efficient** - only fetches one row

### **Method 2: Fetch All and Find Max (Fallback)**

```java
List<ItemParameter> versions = parameterRepository.findAllVersionsByItemIdAndParameterName(itemId, paramName);
ItemParameter latest = versions.get(0); // First is latest due to DESC order
```

---

## API Usage

### **Add Item with Parameters:**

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
  "id": "uuid-here",
  "name": "Laptop",
  "description": "High-performance laptop",
  "category": "Electronics",
  "price": 999.99,
  "quantity": 50,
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

### **Update Item Parameters:**

```http
PUT /api/items/{id}
Content-Type: application/json

{
  "name": "Laptop",
  "description": "Updated description",
  "category": "Electronics",
  "price": 1099.99,
  "quantity": 45,
  "parameters": {
    "param1": "new-value1",  // Creates version 2
    "param2": "value2"       // No change, no new version
  }
}
```

**What Happens:**
- `param1` changed → Creates version 2
- `param2` unchanged → No new version created
- Response returns latest versions of all parameters

---

## Parameter Versioning Logic

### **When Adding Item:**
1. Item is saved
2. All parameters saved with **version = 1**

### **When Updating Item:**
1. Compare new parameter values with current latest
2. **If changed**: Create new version (increment version number)
3. **If unchanged**: Skip (no new version)

### **When Retrieving Item:**
1. For each parameter (param1 to param10):
   - Query: `SELECT * WHERE item_id = ? AND parameter_name = ? LIMIT 1`
   - Returns latest version (due to DESC ordering)
2. Only latest versions are returned in response

---

## Example: Parameter Evolution

```
Item ID: abc-123

Initial State (version 1):
- param1 = "value1-v1"
- param2 = "value2-v1"
- param3 = "value3-v1"

After Update 1:
- param1 = "value1-v2" (changed, new version)
- param2 = "value2-v1" (unchanged)
- param3 = "value3-v2" (changed, new version)

Database State:
item_id | parameter_name | version | parameter_value
--------|----------------|---------|-----------------
abc-123 | param1         | 1       | value1-v1
abc-123 | param1         | 2       | value1-v2  <- Latest
abc-123 | param2         | 1       | value2-v1  <- Latest
abc-123 | param3         | 1       | value3-v1
abc-123 | param3         | 2       | value3-v2  <- Latest

API Response (GET /api/items/abc-123):
{
  "parameters": {
    "param1": {"value": "value1-v2", "version": 2},  // Latest
    "param2": {"value": "value2-v1", "version": 1},  // Latest
    "param3": {"value": "value3-v2", "version": 2}   // Latest
  }
}
```

---

## Performance Considerations

### **Efficient Queries:**
- Uses partition key `(item_id, parameter_name)` - fast lookups
- Clustering key `version DESC` - latest version first
- `LIMIT 1` - only fetches one row per parameter

### **Query Pattern:**
```java
// For each parameter (10 queries total)
for (String paramName : ["param1", "param2", ..., "param10"]) {
    ItemParameter latest = repository.findLatestByItemIdAndParameterName(itemId, paramName);
    // LIMIT 1 ensures only latest version is fetched
}
```

### **Optimization Options:**
1. **Batch Query**: Fetch all parameters in one query (if Cassandra supports it)
2. **Caching**: Cache latest parameters in Redis
3. **Materialized View**: Create view with latest versions only

---

## Validation Rules

1. **Parameter Names**: Must be `param1` to `param10`
2. **Parameter Count**: 1 to 10 parameters allowed
3. **Version Numbers**: Auto-incremented (1, 2, 3, ...)
4. **Latest Version**: Always highest version number

---

## Key Methods

### **getLatestParameters(UUID itemId)**
- Retrieves latest version of each parameter (param1 to param10)
- Uses `LIMIT 1` for efficiency
- Returns Map<String, ParameterInfo>

### **updateParameters(UUID itemId, Map<String, String> newParameters)**
- Compares new values with current latest
- Creates new version only if value changed
- Auto-increments version number

### **getNextVersion(UUID itemId, String paramName)**
- Finds current max version for parameter
- Returns next version number

---

*The system automatically handles versioning and always returns the latest version of each parameter when retrieving items.*
