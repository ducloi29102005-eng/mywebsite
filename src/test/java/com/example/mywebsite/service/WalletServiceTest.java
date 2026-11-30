package com.example.mywebsite.service;

import com.example.mywebsite.model.TopupOrder;
import com.example.mywebsite.model.Wallet;
import com.example.mywebsite.repository.TopupOrderRepository;
import com.example.mywebsite.repository.WalletRepository;
import com.example.mywebsite.repository.WalletTransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private TopupOrderRepository topupOrderRepository;

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private WalletTransactionRepository walletTransactionRepository;

    @InjectMocks
    private WalletService walletService;

    @Test
    void approveTopupOrder_WhenPending_ShouldSuccessAndAddCoins() {
        // 1. Giả lập đơn nạp PENDING và ví Xu hiện tại của User
        TopupOrder order = new TopupOrder();
        order.setId("ORDER_01");
        order.setUserId("USER_01");
        order.setAmountVnd(50000L);
        order.setCoins(50L);
        order.setStatus("PENDING");

        Wallet wallet = new Wallet();
        wallet.setUserId("USER_01");
        wallet.setBalance(100L); // Nếu Wallet dùng tên biến khác (VD: balance), đổi thành setBalance(100L)

        when(topupOrderRepository.findById("ORDER_01")).thenReturn(Optional.of(order));
        when(walletRepository.findByUserId("USER_01")).thenReturn(Optional.of(wallet));

        // 2. Chạy hàm duyệt đơn
        boolean result = walletService.approveTopupOrder("ORDER_01");

        // 3. Kiểm tra kết quả
        assertTrue(result);
        assertEquals("SUCCESS", order.getStatus());
        assertEquals(150L, wallet.getBalance()); // Nếu dùng balance thì đổi thành wallet.getBalance()
        verify(topupOrderRepository, times(1)).save(order);
        verify(walletRepository, times(1)).save(wallet);
    }

    @Test
    void approveTopupOrder_WhenAlreadySuccess_ShouldReturnFalseAndNotAddCoinsAgain() {
        // Chặn lỗi cộng trùng Xu nếu bấm duyệt 2 lần
        TopupOrder order = new TopupOrder();
        order.setId("ORDER_02");
        order.setStatus("SUCCESS");

        when(topupOrderRepository.findById("ORDER_02")).thenReturn(Optional.of(order));

        boolean result = walletService.approveTopupOrder("ORDER_02");

        assertFalse(result);
        verify(walletRepository, never()).save(any());
    }

    @Test
    void rejectTopupOrder_WhenPending_ShouldMarkAsFailed() {
        TopupOrder order = new TopupOrder();
        order.setId("ORDER_03");
        order.setStatus("PENDING");

        when(topupOrderRepository.findById("ORDER_03")).thenReturn(Optional.of(order));

        boolean result = walletService.rejectTopupOrder("ORDER_03");

        assertTrue(result);
        assertEquals("FAILED", order.getStatus());
        verify(topupOrderRepository, times(1)).save(order);
    }
}