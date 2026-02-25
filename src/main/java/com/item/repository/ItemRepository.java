package com.item.repository;

import com.item.entity.Item;
import org.springframework.data.cassandra.repository.CassandraRepository;
import org.springframework.data.cassandra.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ItemRepository extends CassandraRepository<Item, UUID> {
    
    Optional<Item> findById(UUID id);
    
    // Find by category (for read operations)
    @Query("SELECT * FROM items WHERE category = ?0 ALLOW FILTERING")
    List<Item> findByCategory(String category);
    
    // Find by name (for read operations)
    @Query("SELECT * FROM items WHERE name = ?0 ALLOW FILTERING")
    List<Item> findByName(String name);
}
