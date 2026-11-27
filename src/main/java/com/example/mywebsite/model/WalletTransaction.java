package com.example.mywebsite.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;

@Document(collection = "wallet_transactions")
public class WalletTransaction {
    @Id
    private String id;
    private String userId;
    private String type; // TOPUP, SPEND_GAME, SPEND_SHOP
    private long coinsChange; // +xu khi nạp, -xu khi mua
    private long balanceAfter;
    private String description;
    private LocalDateTime createdAt = LocalDateTime.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public long getCoinsChange() { return coinsChange; }
    public void setCoinsChange(long coinsChange) { this.coinsChange = coinsChange; }
    public long getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(long balanceAfter) { this.balanceAfter = balanceAfter; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}