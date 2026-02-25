package com.item.service;

import com.item.entity.OAuthClient;
import com.item.repository.OAuthClientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Initialize default OAuth client on startup
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OAuthClientInitializer implements CommandLineRunner {
    
    private final OAuthClientRepository oAuthClientRepository;
    private final PasswordEncoder passwordEncoder;
    
    @Value("${oauth2.client-id:item-service-client}")
    private String defaultClientId;
    
    @Value("${oauth2.client-secret:item-service-secret}")
    private String defaultClientSecret;
    
    @Override
    public void run(String... args) {
        // Check if default client exists
        if (oAuthClientRepository.findByClientId(defaultClientId).isEmpty()) {
            log.info("Creating default OAuth client: {}", defaultClientId);
            
            String hashedSecret = passwordEncoder.encode(defaultClientSecret);
            
            OAuthClient client = new OAuthClient(
                defaultClientId,
                hashedSecret,
                "Item Service Client"
            );
            client.setScopes("read,write");
            client.setGrantTypes("client_credentials,refresh_token");
            client.setRedirectUris("");
            
            oAuthClientRepository.save(client);
            
            log.info("Default OAuth client created successfully");
        } else {
            log.info("Default OAuth client already exists");
        }
    }
}
