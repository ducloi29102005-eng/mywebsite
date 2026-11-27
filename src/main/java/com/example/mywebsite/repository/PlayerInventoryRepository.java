// PlayerInventoryRepository.java
package com.example.mywebsite.repository;

import com.example.mywebsite.model.PlayerInventory;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface PlayerInventoryRepository extends MongoRepository<PlayerInventory, String> {
    List<PlayerInventory> findByUserIdOrderByAcquiredAtDesc(String userId);
}