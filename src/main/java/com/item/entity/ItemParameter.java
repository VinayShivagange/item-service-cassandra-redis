package com.item.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyClass;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyColumn;
import org.springframework.data.cassandra.core.mapping.Table;
import org.springframework.data.cassandra.core.cql.Ordering;
import org.springframework.data.cassandra.core.cql.PrimaryKeyType;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Item Parameter with Versioning
 * Each parameter can have multiple versions, but we only retrieve the latest
 * 
 * Primary Key: (item_id, parameter_name) - Partition Key
 * Clustering Key: version (DESC) - For ordering by version
 */
@Table("item_parameters")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItemParameter {
    
    @PrimaryKey
    private ItemParameterKey key;
    
    @Column("parameter_value")
    private String parameterValue;
    
    @Column("created_at")
    private LocalDateTime createdAt;
    
    @Column("updated_at")
    private LocalDateTime updatedAt;
    
    // Convenience getters
    public UUID getItemId() {
        return key != null ? key.getItemId() : null;
    }
    
    public String getParameterName() {
        return key != null ? key.getParameterName() : null;
    }
    
    public Integer getVersion() {
        return key != null ? key.getVersion() : null;
    }
    
    public ItemParameter(UUID itemId, String parameterName, Integer version, String parameterValue) {
        this.key = new ItemParameterKey(itemId, parameterName, version);
        this.parameterValue = parameterValue;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
    
    /**
     * Composite Primary Key Class
     */
    @PrimaryKeyClass
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemParameterKey implements Serializable {
        
        @PrimaryKeyColumn(name = "item_id", ordinal = 0, type = PrimaryKeyType.PARTITIONED)
        private UUID itemId;
        
        @PrimaryKeyColumn(name = "parameter_name", ordinal = 1, type = PrimaryKeyType.PARTITIONED)
        private String parameterName; // param1, param2, ..., param10
        
        @PrimaryKeyColumn(name = "version", ordinal = 2, type = PrimaryKeyType.CLUSTERED, ordering = Ordering.DESCENDING)
        private Integer version; // Version number (higher = newer)
        
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ItemParameterKey that = (ItemParameterKey) o;
            return Objects.equals(itemId, that.itemId) &&
                   Objects.equals(parameterName, that.parameterName) &&
                   Objects.equals(version, that.version);
        }
        
        @Override
        public int hashCode() {
            return Objects.hash(itemId, parameterName, version);
        }
    }
}
