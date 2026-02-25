-- Cassandra Tables for OAuth and Users
-- This is optional as Spring Boot will create them automatically

USE item_keyspace;

-- Users table
CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY,
    username TEXT,
    email TEXT,
    password_hash TEXT,
    enabled BOOLEAN,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

-- OAuth Clients table
CREATE TABLE IF NOT EXISTS oauth_clients (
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

-- Indexes
CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_oauth_clients_client_id ON oauth_clients(client_id);
