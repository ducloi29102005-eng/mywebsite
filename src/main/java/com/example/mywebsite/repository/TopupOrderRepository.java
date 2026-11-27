// TopupOrderRepository.java
package com.example.mywebsite.repository;

import com.example.mywebsite.model.TopupOrder;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface TopupOrderRepository extends MongoRepository<TopupOrder, String> {
    List<TopupOrder> findByUserIdOrderByCreatedAtDesc(String userId);
    List<TopupOrder> findAllByOrderByCreatedAtDesc();
    List<TopupOrder> findByStatusOrderByCreatedAtDesc(String status);
}