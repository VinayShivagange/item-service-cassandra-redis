-- Item Parameters Table with Versioning
-- This is optional as Spring Boot will create them automatically

USE item_keyspace;

-- Item Parameters table with composite primary key
CREATE TABLE IF NOT EXISTS item_parameters (
    item_id UUID,
    parameter_name TEXT,  -- param1, param2, ..., param10
    version INT,
    parameter_value TEXT,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    PRIMARY KEY ((item_id, parameter_name), version)
) WITH CLUSTERING ORDER BY (version DESC);

-- Index for finding all parameters of an item
CREATE INDEX IF NOT EXISTS idx_item_params_item_id ON item_parameters(item_id);

-- Example data structure:
-- item_id | parameter_name | version | parameter_value
-- --------|----------------|---------|----------------
-- uuid-1  | param1         | 1       | "value1-v1"
-- uuid-1  | param1         | 2       | "value1-v2"  <- Latest
-- uuid-1  | param2         | 1       | "value2-v1"  <- Latest
-- uuid-1  | param3         | 1       | "value3-v1"  <- Latest
-- ...

-- When querying, we get latest version (highest version number) of each parameter
