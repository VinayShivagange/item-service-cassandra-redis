package com.item.controller;

import com.item.dto.ItemRequest;
import com.item.dto.ItemResponse;
import com.item.service.ItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {
    
    private final ItemService itemService;
    
    /**
     * Add item - Write-heavy operation to Cassandra
     * Rate limiting handled by filter before controller
     */
    @PostMapping
    public ResponseEntity<ItemResponse> addItem(@Valid @RequestBody ItemRequest request) {
        ItemResponse response = itemService.addItem(request);
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).body(response);
    }
    
    /**
     * Get item by ID - Read operation with Redis cache
     * Rate limiting handled by filter before controller
     */
    @GetMapping("/{id}")
    public ResponseEntity<ItemResponse> getItem(@PathVariable UUID id) {
        ItemResponse response = itemService.getItem(id);
        return ResponseEntity.ok(response);
    }
    
    /**
     * Get items by category - Read operation
     */
    @GetMapping("/category/{category}")
    public ResponseEntity<List<ItemResponse>> getItemsByCategory(@PathVariable String category) {
        List<ItemResponse> items = itemService.getItemsByCategory(category);
        return ResponseEntity.ok(items);
    }
    
    /**
     * Get all items - Read operation
     */
    @GetMapping
    public ResponseEntity<List<ItemResponse>> getAllItems() {
        List<ItemResponse> items = itemService.getAllItems();
        return ResponseEntity.ok(items);
    }
    
    /**
     * Update item
     */
    @PutMapping("/{id}")
    public ResponseEntity<ItemResponse> updateItem(
            @PathVariable UUID id,
            @Valid @RequestBody ItemRequest request) {
        ItemResponse response = itemService.updateItem(id, request);
        return ResponseEntity.ok(response);
    }
    
    /**
     * Delete item
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteItem(@PathVariable UUID id) {
        itemService.deleteItem(id);
        return ResponseEntity.noContent().build();
    }
}
