package com.example.mywebsite.service;

import com.example.mywebsite.model.*;
import com.example.mywebsite.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final TopupOrderRepository topupOrderRepository;
    private final PlayerInventoryRepository inventoryRepository;
    private final WalletTransactionRepository transactionRepository;

    public WalletService(WalletRepository walletRepository,
                         TopupOrderRepository topupOrderRepository,
                         PlayerInventoryRepository inventoryRepository,
                         WalletTransactionRepository transactionRepository) {
        this.walletRepository = walletRepository;
        this.topupOrderRepository = topupOrderRepository;
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
    }

    public Wallet getOrCreateWallet(String userId) {
        return walletRepository.findByUserId(userId)
                .orElseGet(() -> walletRepository.save(new Wallet(userId)));
    }

    /**
     * Luồng 1: Nạp tiền thật qua cổng thanh toán
     * @param paymentSuccess kết quả trả về từ cổng thanh toán (true: Thành công, false: Thất bại)
     */
    public TopupOrder processTopup(String userId, long amountVnd, String paymentMethod, boolean paymentSuccess) {
        long coins = amountVnd / 1000; // Quy đổi: 1.000 VND = 1 Xu

        TopupOrder order = new TopupOrder();
        order.setUserId(userId);
        order.setAmountVnd(amountVnd);
        order.setCoins(coins);
        order.setPaymentMethod(paymentMethod);
        order.setCreatedAt(LocalDateTime.now());

        if (!paymentSuccess) {
            // Nhánh KHÔNG: Đơn FAILED, không cộng xu
            order.setStatus("FAILED");
            return topupOrderRepository.save(order);
        }
        // THÊM MỚI: Nếu là chuyển khoản ngân hàng (BANK) -> Lưu PENDING chờ Admin duyệt
        if ("BANK".equalsIgnoreCase(paymentMethod)) {
            order.setStatus("PENDING");
            return topupOrderRepository.save(order);
        }

        // Nhánh CÓ: Cộng xu vào ví tiền ảo
        order.setStatus("SUCCESS");
        topupOrderRepository.save(order);

        Wallet wallet = getOrCreateWallet(userId);
        wallet.setBalance(wallet.getBalance() + coins);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        // Ghi lịch sử giao dịch nạp
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setType("TOPUP");
        tx.setCoinsChange(coins);
        tx.setBalanceAfter(wallet.getBalance());
        tx.setDescription("Nạp " + coins + " xu qua " + paymentMethod);
        transactionRepository.save(tx);

        return order;
    }

    /**
     * Luồng 2: Chi tiêu xu (trong GAME hoặc SHOP)
     * Trả về null nếu thành công, hoặc chuỗi thông báo lỗi nếu thiếu xu
     */
    public String spendCoins(String userId, String channel, String itemCode, String itemName, long priceCoins) {
        Wallet wallet = getOrCreateWallet(userId);

        // Kiểm tra: Đủ số dư?
        if (wallet.getBalance() < priceCoins) {
            long missing = priceCoins - wallet.getBalance();
            return "Không đủ xu! Bạn còn thiếu " + missing + " xu. Vui lòng nạp thêm.";
        }

        // 1. Trừ xu trong ví
        wallet.setBalance(wallet.getBalance() - priceCoins);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        // 2. Cấp vật phẩm vào kho người chơi
        PlayerInventory item = new PlayerInventory();
        item.setUserId(userId);
        item.setItemCode(itemCode);
        item.setItemName(itemName);
        item.setChannel(channel); // GAME hoặc SHOP
        inventoryRepository.save(item);

        // 3. Ghi lịch sử giao dịch
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setType("GAME".equalsIgnoreCase(channel) ? "SPEND_GAME" : "SPEND_SHOP");
        tx.setCoinsChange(-priceCoins);
        tx.setBalanceAfter(wallet.getBalance());
        tx.setDescription("Mua [" + channel + "]: " + itemName);
        transactionRepository.save(tx);

        return null; // Thành công
    }
    /**
     * Thanh toán đơn hàng Shop bằng Xu
     * @return null nếu thành công, hoặc thông báo lỗi nếu không đủ xu
     */
    public String payOrderWithCoins(String userId, long totalAmountVnd, String orderDesc) {
        long requiredCoins = (long) Math.ceil(totalAmountVnd / 1000.0);
        Wallet wallet = getOrCreateWallet(userId);

        if (wallet.getBalance() < requiredCoins) {
            long missing = requiredCoins - wallet.getBalance();
            return "Số dư không đủ! Đơn hàng cần " + requiredCoins + " Xu (bạn còn thiếu " + missing + " Xu). Vui lòng nạp thêm.";
        }

        // Trừ xu trong ví
        wallet.setBalance(wallet.getBalance() - requiredCoins);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        // Ghi lịch sử giao dịch ví
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setType("SPEND_SHOP");
        tx.setCoinsChange(-requiredCoins);
        tx.setBalanceAfter(wallet.getBalance());
        tx.setDescription("Thanh toán đơn hàng: " + orderDesc + " (Thu hộ 0 đ)");
        transactionRepository.save(tx);

        return null;
    }
    /**
     * Admin duyệt đơn nạp PENDING -> chuyển SUCCESS, cộng xu và ghi lịch sử
     */
    public boolean approveTopupOrder(String orderId) {
        TopupOrder order = topupOrderRepository.findById(orderId).orElse(null);
        if (order == null || !"PENDING".equals(order.getStatus())) {
            return false;
        }

        order.setStatus("SUCCESS");
        topupOrderRepository.save(order);

        Wallet wallet = getOrCreateWallet(order.getUserId());
        wallet.setBalance(wallet.getBalance() + order.getCoins());
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(order.getUserId());
        tx.setType("TOPUP");
        tx.setCoinsChange(order.getCoins());
        tx.setBalanceAfter(wallet.getBalance());
        tx.setDescription("Admin duyệt nạp " + order.getCoins() + " xu qua " + order.getPaymentMethod());
        transactionRepository.save(tx);

        return true;
    }

    /**
     * Admin từ chối đơn nạp PENDING -> chuyển FAILED, không cộng xu
     */
    public boolean rejectTopupOrder(String orderId) {
        TopupOrder order = topupOrderRepository.findById(orderId).orElse(null);
        if (order == null || !"PENDING".equals(order.getStatus())) {
            return false;
        }

        order.setStatus("FAILED");
        topupOrderRepository.save(order);
        return true;
    }
}