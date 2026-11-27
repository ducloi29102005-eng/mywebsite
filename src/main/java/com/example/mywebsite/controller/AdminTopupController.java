package com.example.mywebsite.controller;

import com.example.mywebsite.model.TopupOrder;
import com.example.mywebsite.repository.TopupOrderRepository;
import com.example.mywebsite.service.WalletService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/admin/topups")
@PreAuthorize("hasAnyAuthority('ADMIN', 'ROLE_ADMIN', 'TOPUP_MANAGER', 'ROLE_TOPUP_MANAGER')")
public class AdminTopupController {

    private final TopupOrderRepository topupOrderRepository;
    private final WalletService walletService;

    public AdminTopupController(TopupOrderRepository topupOrderRepository, WalletService walletService) {
        this.topupOrderRepository = topupOrderRepository;
        this.walletService = walletService;
    }

    @GetMapping
    public String showTopupManagement(@RequestParam(value = "status", defaultValue = "ALL") String status,
                                      Principal principal,
                                      Model model) {
        List<TopupOrder> allOrders = topupOrderRepository.findAllByOrderByCreatedAtDesc();

        // Thống kê tổng quan
        long pendingCount = allOrders.stream().filter(o -> "PENDING".equals(o.getStatus())).count();
        long totalRevenueVnd = allOrders.stream()
                .filter(o -> "SUCCESS".equals(o.getStatus()))
                .mapToLong(TopupOrder::getAmountVnd)
                .sum();
        long totalCoinsIssued = allOrders.stream()
                .filter(o -> "SUCCESS".equals(o.getStatus()))
                .mapToLong(TopupOrder::getCoins)
                .sum();

        // Lọc danh sách theo tab trạng thái
        List<TopupOrder> filteredOrders = "ALL".equalsIgnoreCase(status)
                ? allOrders
                : topupOrderRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase());

        model.addAttribute("orders", filteredOrders);
        model.addAttribute("selectedStatus", status.toUpperCase());
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("totalRevenueVnd", totalRevenueVnd);
        model.addAttribute("totalCoinsIssued", totalCoinsIssued);
        model.addAttribute("adminUsername", principal != null ? principal.getName() : "ADMIN");

        return "admin-topups";
    }

    @PostMapping("/approve")
    public String approveOrder(@RequestParam("orderId") String orderId, RedirectAttributes redirectAttributes) {
        boolean ok = walletService.approveTopupOrder(orderId);
        if (ok) {
            redirectAttributes.addFlashAttribute("successMsg", "Đã duyệt đơn nạp và cộng Xu vào ví người chơi!");
        } else {
            redirectAttributes.addFlashAttribute("errorMsg", "Không thể duyệt đơn này (đơn không tồn tại hoặc đã được xử lý).");
        }
        return "redirect:/admin/topups";
    }

    @PostMapping("/reject")
    public String rejectOrder(@RequestParam("orderId") String orderId, RedirectAttributes redirectAttributes) {
        boolean ok = walletService.rejectTopupOrder(orderId);
        if (ok) {
            redirectAttributes.addFlashAttribute("successMsg", "Đã từ chối đơn nạp (chuyển trạng thái FAILED).");
        } else {
            redirectAttributes.addFlashAttribute("errorMsg", "Không thể từ chối đơn này (đơn không tồn tại hoặc đã được xử lý).");
        }
        return "redirect:/admin/topups";
    }
}