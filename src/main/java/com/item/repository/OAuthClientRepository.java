package com.item.repository;

import com.item.entity.OAuthClient;
import org.springframework.data.cassandra.repository.CassandraRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OAuthClientRepository extends CassandraRepository<OAuthClient, UUID> {
    
    Optional<OAuthClient> findByClientId(String clientId);
    
    boolean existsByClientId(String clientId);
}
