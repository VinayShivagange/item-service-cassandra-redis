package com.item.service;

import com.item.entity.OAuthClient;
import com.item.repository.OAuthClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomOAuth2ClientService implements RegisteredClientRepository {
    
    private final OAuthClientRepository oAuthClientRepository;
    
    @Override
    public void save(RegisteredClient registeredClient) {
        // Implementation for saving clients
        // This can be used for dynamic client registration
        // For now, clients are managed manually in Cassandra
    }
    
    @Override
    public RegisteredClient findById(String id) {
        OAuthClient client = oAuthClientRepository.findById(UUID.fromString(id))
            .orElse(null);
        
        if (client == null) {
            return null;
        }
        
        return buildRegisteredClient(client);
    }
    
    @Override
    public RegisteredClient findByClientId(String clientId) {
        OAuthClient client = oAuthClientRepository.findByClientId(clientId)
            .orElse(null);
        
        if (client == null) {
            return null;
        }
        
        return buildRegisteredClient(client);
    }
    
    private RegisteredClient buildRegisteredClient(OAuthClient client) {
        // Parse grant types
        String[] grantTypesArray = client.getGrantTypes() != null 
            ? client.getGrantTypes().split(",") 
            : new String[]{"client_credentials", "refresh_token"};
        
        RegisteredClient.Builder builder = RegisteredClient.withId(client.getId().toString())
            .clientId(client.getClientId())
            .clientSecret(client.getClientSecretHash())
            .clientName(client.getClientName())
            .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
            .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST);
        
        // Add grant types
        for (String grantType : grantTypesArray) {
            builder.authorizationGrantType(new AuthorizationGrantType(grantType.trim()));
        }
        
        // Parse scopes
        if (client.getScopes() != null && !client.getScopes().isEmpty()) {
            String[] scopes = client.getScopes().split(",");
            for (String scope : scopes) {
                builder.scope(scope.trim());
            }
        } else {
            builder.scope("read").scope("write");
        }
        
        // Parse redirect URIs
        if (client.getRedirectUris() != null && !client.getRedirectUris().isEmpty()) {
            String[] redirectUris = client.getRedirectUris().split(",");
            for (String uri : redirectUris) {
                builder.redirectUri(uri.trim());
            }
        }
        
        // Client settings
        builder.clientSettings(ClientSettings.builder()
            .requireAuthorizationConsent(false)
            .build());
        
        // Token settings
        builder.tokenSettings(TokenSettings.builder()
            .accessTokenTimeToLive(Duration.ofHours(1))
            .refreshTokenTimeToLive(Duration.ofDays(1))
            .reuseRefreshTokens(true)
            .build());
        
        return builder.build();
    }
}
