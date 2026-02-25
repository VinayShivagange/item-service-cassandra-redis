-- Cassandra Keyspace and Table Creation Script
-- This is optional as Spring Boot will create them automatically with schema-action: CREATE_IF_NOT_EXISTS

-- Create keyspace
CREATE KEYSPACE IF NOT EXISTS item_keyspace
WITH replication = {
    'class': 'SimpleStrategy',
    'replication_factor': 1
};

USE item_keyspace;

-- Create items table
CREATE TABLE IF NOT EXISTS items (
    id UUID PRIMARY KEY,
    name TEXT,
    description TEXT,
    category TEXT,
    price DOUBLE,
    quantity INT,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

-- Create indexes for read operations
CREATE INDEX IF NOT EXISTS idx_items_category ON items(category);
CREATE INDEX IF NOT EXISTS idx_items_name ON items(name);
