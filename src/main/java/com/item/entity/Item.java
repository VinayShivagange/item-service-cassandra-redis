package com.item.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Table("items")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Item {
    
    @PrimaryKey
    private UUID id;
    
    @Column("name")
    private String name;
    
    @Column("description")
    private String description;
    
    @Column("category")
    private String category;
    
    @Column("price")
    private Double price;
    
    @Column("quantity")
    private Integer quantity;
    
    @Column("created_at")
    private LocalDateTime createdAt;
    
    @Column("updated_at")
    private LocalDateTime updatedAt;
    
    // Constructor for creating new items
    public Item(String name, String description, String category, Double price, Integer quantity) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.description = description;
        this.category = category;
        this.price = price;
        this.quantity = quantity;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
}
