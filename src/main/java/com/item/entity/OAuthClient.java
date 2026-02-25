package com.item.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Table("oauth_clients")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OAuthClient {
    
    @PrimaryKey
    private UUID id;
    
    @Column("client_id")
    private String clientId;
    
    @Column("client_secret_hash")
    private String clientSecretHash; // BCrypt hashed
    
    @Column("client_name")
    private String clientName;
    
    @Column("scopes")
    private String scopes; // Comma-separated scopes
    
    @Column("grant_types")
    private String grantTypes; // Comma-separated: authorization_code,client_credentials,refresh_token
    
    @Column("redirect_uris")
    private String redirectUris; // Comma-separated URIs
    
    @Column("enabled")
    private Boolean enabled = true;
    
    @Column("created_at")
    private LocalDateTime createdAt;
    
    public OAuthClient(String clientId, String clientSecretHash, String clientName) {
        this.id = UUID.randomUUID();
        this.clientId = clientId;
        this.clientSecretHash = clientSecretHash;
        this.clientName = clientName;
        this.enabled = true;
        this.createdAt = LocalDateTime.now();
    }
}
