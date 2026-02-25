package com.item.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItemResponse {
    private UUID id;
    private String name;
    private String description;
    private String category;
    private Double price;
    private Integer quantity;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    /**
     * Latest version of each parameter (param1 to param10)
     * Key: parameter name (param1, param2, ..., param10)
     * Value: latest parameter value
     */
    private Map<String, ParameterInfo> parameters;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParameterInfo {
        private String value;
        private Integer version;
        private LocalDateTime updatedAt;
    }
}
