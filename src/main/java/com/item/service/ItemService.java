package com.item.service;

import com.item.dto.ItemRequest;
import com.item.dto.ItemResponse;
import com.item.entity.Item;
import com.item.entity.ItemParameter;
import com.item.repository.ItemRepository;
import com.item.repository.ItemParameterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ItemService {
    
    private final ItemRepository itemRepository;
    private final ItemParameterRepository parameterRepository;
    
    // Parameter names: param1 to param10
    private static final List<String> PARAMETER_NAMES = Arrays.asList(
        "param1", "param2", "param3", "param4", "param5",
        "param6", "param7", "param8", "param9", "param10"
    );
    
    /**
     * Add item - Write-heavy operation to Cassandra
     * Saves item with 10 parameters (latest version of each)
     * Cache is evicted to ensure consistency
     */
    @Transactional
    @CacheEvict(value = "items", allEntries = true)
    public ItemResponse addItem(ItemRequest request) {
        log.info("Adding item: {} with {} parameters", request.getName(), request.getParameters().size());
        
        // Validate parameters
        validateParameters(request.getParameters());
        
        // Create item entity
        Item item = new Item(
            request.getName(),
            request.getDescription(),
            request.getCategory(),
            request.getPrice(),
            request.getQuantity()
        );
        
        // Save item to Cassandra (write-heavy)
        item = itemRepository.save(item);
        
        // Save parameters (version 1 for each parameter)
        saveParameters(item.getId(), request.getParameters(), 1);
        
        log.info("Item saved successfully with ID: {} and {} parameters", 
            item.getId(), request.getParameters().size());
        
        return convertToResponse(item);
    }
    
    /**
     * Save parameters for an item
     */
    private void saveParameters(UUID itemId, Map<String, String> parameters, int version) {
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            String paramName = entry.getKey();
            String paramValue = entry.getValue();
            
            ItemParameter parameter = new ItemParameter(
                itemId,
                paramName,
                version,
                paramValue
            );
            
            parameterRepository.save(parameter);
            log.debug("Saved parameter: {} = {} (version {})", paramName, paramValue, version);
        }
    }
    
    /**
     * Validate parameters (must be param1 to param10)
     */
    private void validateParameters(Map<String, String> parameters) {
        if (parameters == null || parameters.isEmpty()) {
            throw new IllegalArgumentException("At least one parameter is required");
        }
        
        if (parameters.size() > 10) {
            throw new IllegalArgumentException("Maximum 10 parameters allowed");
        }
        
        for (String paramName : parameters.keySet()) {
            if (!PARAMETER_NAMES.contains(paramName)) {
                throw new IllegalArgumentException(
                    String.format("Invalid parameter name: %s. Must be param1 to param10", paramName));
            }
        }
    }
    
    /**
     * Get item by ID - Read operation with Redis cache
     * Retrieves only the latest version of each parameter
     */
    @Cacheable(value = "items", key = "#id")
    public ItemResponse getItem(UUID id) {
        log.info("Fetching item with ID: {}", id);
        
        Item item = itemRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Item not found with ID: " + id));
        
        // Get latest version of each parameter
        Map<String, ItemResponse.ParameterInfo> latestParameters = getLatestParameters(id);
        
        log.info("Item found: {} with {} parameters", item.getName(), latestParameters.size());
        
        ItemResponse response = convertToResponse(item);
        response.setParameters(latestParameters);
        return response;
    }
    
    /**
     * Get latest version of each parameter for an item
     * Only returns the most recent version of each parameter (param1 to param10)
     * Since Cassandra orders by version DESC, first result is always latest
     */
    private Map<String, ItemResponse.ParameterInfo> getLatestParameters(UUID itemId) {
        Map<String, ItemResponse.ParameterInfo> latestParams = new HashMap<>();
        
        // For each parameter name (param1 to param10), get latest version
        for (String paramName : PARAMETER_NAMES) {
            ItemParameter latest = parameterRepository.findLatestByItemIdAndParameterName(itemId, paramName);
            
            if (latest != null) {
                ItemResponse.ParameterInfo paramInfo = new ItemResponse.ParameterInfo(
                    latest.getParameterValue(),
                    latest.getVersion(),
                    latest.getUpdatedAt()
                );
                latestParams.put(paramName, paramInfo);
            }
        }
        
        log.debug("Found {} latest parameters for item {}", latestParams.size(), itemId);
        return latestParams;
    }
    
    /**
     * Get items by category - Read operation (small read)
     */
    public List<ItemResponse> getItemsByCategory(String category) {
        log.info("Fetching items by category: {}", category);
        
        List<Item> items = itemRepository.findByCategory(category);
        
        return items.stream()
            .map(this::convertToResponse)
            .collect(Collectors.toList());
    }
    
    /**
     * Get all items - Read operation (small read)
     */
    public List<ItemResponse> getAllItems() {
        log.info("Fetching all items");
        
        List<Item> items = itemRepository.findAll();
        
        return items.stream()
            .map(this::convertToResponse)
            .collect(Collectors.toList());
    }
    
    /**
     * Update item - Write operation
     * Updates parameters by creating new versions (only changed parameters)
     */
    @Transactional
    @CacheEvict(value = "items", key = "#id")
    public ItemResponse updateItem(UUID id, ItemRequest request) {
        log.info("Updating item with ID: {}", id);
        
        Item item = itemRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Item not found with ID: " + id));
        
        // Update item fields
        item.setName(request.getName());
        item.setDescription(request.getDescription());
        item.setCategory(request.getCategory());
        item.setPrice(request.getPrice());
        item.setQuantity(request.getQuantity());
        item.setUpdatedAt(LocalDateTime.now());
        
        item = itemRepository.save(item);
        
        // Update parameters (create new versions for changed parameters)
        if (request.getParameters() != null && !request.getParameters().isEmpty()) {
            validateParameters(request.getParameters());
            updateParameters(id, request.getParameters());
        }
        
        log.info("Item updated successfully: {}", item.getId());
        
        ItemResponse response = convertToResponse(item);
        response.setParameters(getLatestParameters(id));
        return response;
    }
    
    /**
     * Update parameters by creating new versions
     * Only creates new version if parameter value changed
     */
    private void updateParameters(UUID itemId, Map<String, String> newParameters) {
        // Get current latest parameters
        Map<String, ItemResponse.ParameterInfo> currentParams = getLatestParameters(itemId);
        
        for (Map.Entry<String, String> entry : newParameters.entrySet()) {
            String paramName = entry.getKey();
            String newValue = entry.getValue();
            
            // Check if value changed
            boolean needsUpdate = true;
            if (currentParams.containsKey(paramName)) {
                String currentValue = currentParams.get(paramName).getValue();
                if (currentValue.equals(newValue)) {
                    needsUpdate = false; // No change, skip
                }
            }
            
            if (needsUpdate) {
                // Get current max version for this parameter
                int nextVersion = getNextVersion(itemId, paramName);
                
                // Create new version
                ItemParameter newParam = new ItemParameter(
                    itemId,
                    paramName,
                    nextVersion,
                    newValue
                );
                
                parameterRepository.save(newParam);
                log.debug("Created new version {} for parameter {}: {}", nextVersion, paramName, newValue);
            }
        }
    }
    
    /**
     * Get next version number for a parameter
     */
    private int getNextVersion(UUID itemId, String paramName) {
        List<ItemParameter> versions = parameterRepository.findAllVersionsByItemIdAndParameterName(itemId, paramName);
        
        if (versions.isEmpty()) {
            return 1; // First version
        }
        
        // Find max version and increment
        // Since ordered DESC, first element has highest version
        int maxVersion = versions.get(0).getVersion();
        
        return maxVersion + 1;
    }
    
    /**
     * Delete item - Write operation
     * Also deletes all parameter versions
     */
    @Transactional
    @CacheEvict(value = "items", key = "#id")
    public void deleteItem(UUID id) {
        log.info("Deleting item with ID: {}", id);
        
        Item item = itemRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Item not found with ID: " + id));
        
        // Delete all parameter versions
        List<ItemParameter> parameters = parameterRepository.findByItemId(id);
        parameterRepository.deleteAll(parameters);
        log.debug("Deleted {} parameter versions", parameters.size());
        
        // Delete item
        itemRepository.delete(item);
        log.info("Item deleted successfully: {}", id);
    }
    
    /**
     * Get items by category - includes latest parameters
     */
    public List<ItemResponse> getItemsByCategory(String category) {
        log.info("Fetching items by category: {}", category);
        
        List<Item> items = itemRepository.findByCategory(category);
        
        return items.stream()
            .map(item -> {
                ItemResponse response = convertToResponse(item);
                response.setParameters(getLatestParameters(item.getId()));
                return response;
            })
            .collect(Collectors.toList());
    }
    
    /**
     * Get all items - includes latest parameters
     */
    public List<ItemResponse> getAllItems() {
        log.info("Fetching all items");
        
        List<Item> items = itemRepository.findAll();
        
        return items.stream()
            .map(item -> {
                ItemResponse response = convertToResponse(item);
                response.setParameters(getLatestParameters(item.getId()));
                return response;
            })
            .collect(Collectors.toList());
    }
    
    private ItemResponse convertToResponse(Item item) {
        ItemResponse response = new ItemResponse();
        response.setId(item.getId());
        response.setName(item.getName());
        response.setDescription(item.getDescription());
        response.setCategory(item.getCategory());
        response.setPrice(item.getPrice());
        response.setQuantity(item.getQuantity());
        response.setCreatedAt(item.getCreatedAt());
        response.setUpdatedAt(item.getUpdatedAt());
        return response;
    }
}
