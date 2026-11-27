package com.example.mywebsite.controller;

import com.example.mywebsite.model.TopupOrder;
import com.example.mywebsite.model.Wallet;
import com.example.mywebsite.repository.PlayerInventoryRepository;
import com.example.mywebsite.repository.TopupOrderRepository;
import com.example.mywebsite.repository.WalletTransactionRepository;
import com.example.mywebsite.service.WalletService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/wallet")
public class WalletController {

    private final WalletService walletService;
    private final TopupOrderRepository topupOrderRepository;
    private final PlayerInventoryRepository inventoryRepository;
    private final WalletTransactionRepository transactionRepository;

    public WalletController(WalletService walletService,
                            TopupOrderRepository topupOrderRepository,
                            PlayerInventoryRepository inventoryRepository,
                            WalletTransactionRepository transactionRepository) {
        this.walletService = walletService;
        this.topupOrderRepository = topupOrderRepository;
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
    }

    @GetMapping
    public String walletPage(Principal principal, Model model) {
        if (principal == null) return "redirect:/login";
        String userId = principal.getName(); // Dùng username đang đăng nhập làm định danh

        Wallet wallet = walletService.getOrCreateWallet(userId);
        model.addAttribute("wallet", wallet);
        model.addAttribute("topupOrders", topupOrderRepository.findByUserIdOrderByCreatedAtDesc(userId));
        model.addAttribute("inventories", inventoryRepository.findByUserIdOrderByAcquiredAtDesc(userId));
        model.addAttribute("transactions", transactionRepository.findByUserIdOrderByCreatedAtDesc(userId));
        return "wallet";
    }

    // Xử lý nạp tiền (tham số simulateSuccess dùng để test cả 2 nhánh Thành công / Thất bại)
    @PostMapping("/topup")
    public String topup(Principal principal,
                        @RequestParam long amountVnd,
                        @RequestParam String paymentMethod,
                        @RequestParam(defaultValue = "true") boolean simulateSuccess,
                        RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        TopupOrder order = walletService.processTopup(principal.getName(), amountVnd, paymentMethod, simulateSuccess);

        if ("SUCCESS".equals(order.getStatus())) {
            redirectAttributes.addFlashAttribute("successMsg",
                    "Nạp thành công! Đã cộng +" + order.getCoins() + " xu vào ví.");
        } else if ("PENDING".equals(order.getStatus())) {
            redirectAttributes.addFlashAttribute("successMsg",
                    "Đã ghi nhận yêu cầu chuyển khoản (" + order.getCoins() + " xu). Vui lòng chờ Admin kiểm tra và duyệt!");
        } else {
            redirectAttributes.addFlashAttribute("errorMsg",
                    "Thanh toán thất bại! Đơn nạp bị đánh dấu FAILED và không cộng xu.");
        }
        return "redirect:/wallet";
    }

    // Xử lý chi tiêu xu (In-game hoặc Shop)
    @PostMapping("/spend")
    public String spend(Principal principal,
                        @RequestParam String channel,
                        @RequestParam String itemCode,
                        @RequestParam String itemName,
                        @RequestParam long priceCoins,
                        RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        String error = walletService.spendCoins(principal.getName(), channel, itemCode, itemName, priceCoins);

        if (error != null) {
            redirectAttributes.addFlashAttribute("errorMsg", error);
        } else {
            redirectAttributes.addFlashAttribute("successMsg",
                    "Mua thành công \"" + itemName + "\" (-" + priceCoins + " xu). Vật phẩm đã vào kho!");
        }
        return "redirect:/wallet";
    }
}