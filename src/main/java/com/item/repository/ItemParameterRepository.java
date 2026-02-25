package com.item.repository;

import com.item.entity.ItemParameter;
import org.springframework.data.cassandra.repository.CassandraRepository;
import org.springframework.data.cassandra.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ItemParameterRepository extends CassandraRepository<ItemParameter, ItemParameter.ItemParameterKey> {
    
    /**
     * Find all parameters for an item
     * Note: Cassandra requires partition key, so we use ALLOW FILTERING
     */
    @Query("SELECT * FROM item_parameters WHERE item_id = ?0 ALLOW FILTERING")
    List<ItemParameter> findByItemId(UUID itemId);
    
    /**
     * Find parameters by item ID and parameter name
     * Returns all versions, ordered by version descending (due to CLUSTERING ORDER BY version DESC)
     * First result is the latest version
     */
    @Query("SELECT * FROM item_parameters WHERE item_id = ?0 AND parameter_name = ?1")
    List<ItemParameter> findByItemIdAndParameterName(UUID itemId, String parameterName);
    
    /**
     * Find latest version of a specific parameter
     * Since version is ordered DESC, first result is latest
     * Note: Cassandra requires both partition key components (item_id, parameter_name)
     */
    @Query("SELECT * FROM item_parameters WHERE item_id = ?0 AND parameter_name = ?1 LIMIT 1")
    ItemParameter findLatestByItemIdAndParameterName(UUID itemId, String parameterName);
    
    /**
     * Find all versions of a parameter (ordered by version DESC - latest first)
     */
    @Query("SELECT * FROM item_parameters WHERE item_id = ?0 AND parameter_name = ?1")
    List<ItemParameter> findAllVersionsByItemIdAndParameterName(UUID itemId, String parameterName);
    
    /**
     * Delete all versions of a parameter
     */
    @Query("DELETE FROM item_parameters WHERE item_id = ?0 AND parameter_name = ?1")
    void deleteByItemIdAndParameterName(UUID itemId, String parameterName);
}
