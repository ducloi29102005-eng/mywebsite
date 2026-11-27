package com.example.mywebsite.controller;

import com.example.mywebsite.model.Product;
import com.example.mywebsite.model.User;
import com.example.mywebsite.service.AdminService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import jakarta.annotation.PostConstruct; // Nếu báo đỏ, đổi chữ jakarta thành javax

import java.security.Principal;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private AdminService adminService;

    // Hàm này sẽ tự động chạy 1 lần duy nhất mỗi khi bật Server
    @PostConstruct
    public void initDefaultPermissions() {
        try {
            // Tự động tạo quyền nếu DB chưa có
            adminService.createNewPermission("ORDER_READ", "Xem danh sách Đơn hàng");
            adminService.createNewPermission("ORDER_WRITE", "Xử lý & Cập nhật Đơn hàng");

            // Bạn có thể thêm các quyền mặc định khác ở đây (VD: PRODUCT_READ, USER_READ...)
        } catch (Exception e) {
            // Nếu quyền đã tồn tại trong Database, hệ thống sẽ bỏ qua và không báo lỗi
        }
    }

    // ==================== CÁC CHỨC NĂNG QUẢN LÝ TÀI KHOẢN ====================

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'READ')")
    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        model.addAttribute("users", adminService.getAllUsers());
        model.addAttribute("allPermissions", adminService.getAllPermissions());
        model.addAttribute("allRolePermissions", adminService.getAllRolePermissions());

        String currentUserId = adminService.getUserIdFromPrincipal(principal);
        User currentUser = adminService.getCurrentUser(currentUserId);
        if (currentUser != null) {
            model.addAttribute("currentUser", currentUser);
        }

        return "admin-dashboard";
    }

    @GetMapping({"", "/", "/login"})
    public String redirectToDashboard(Principal principal) {
        String userId = adminService.getUserIdFromPrincipal(principal);
        User currentUser = adminService.getCurrentUser(userId);

        if (currentUser != null) {
            String role = currentUser.getRole();
            if (role != null && role.contains("ADMIN")) {
                return "redirect:/admin/dashboard";
            }
            if (role != null && (role.contains("SHOP_MANAGER") || role.contains("EMPLOYEE")
                    || role.contains("ORDER_MANAGER") || role.contains("CUSTOMER_SUPPORT")
                    || role.contains("TOPUP_MANAGER"))) {

                org.springframework.security.core.Authentication auth = (org.springframework.security.core.Authentication) principal;

                boolean isTopupManager = role.contains("TOPUP_MANAGER");
                boolean isCustomerSupport = role.contains("CUSTOMER_SUPPORT");
                boolean canReadOrder = role.contains("ORDER_MANAGER") || auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ORDER_READ"));
                boolean canReadProduct = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("PRODUCT_READ"));
                boolean canReadUser = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("USER_READ"));

                if (isTopupManager) {
                    return "redirect:/admin/topups";
                } else if (isCustomerSupport) {
                    return "redirect:/admin/chat";
                } else if (canReadOrder) {
                    return "redirect:/admin/orders";
                } else if (canReadProduct) {
                    return "redirect:/admin/products";
                } else if (canReadUser) {
                    return "redirect:/admin/dashboard";
                } else {
                    return "redirect:/";
                }
            }
        }
        return "redirect:/admin/dashboard";
    }
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'WRITE')")
    @PostMapping("/users/update-role")
    public String updateRole(@RequestParam String userId,
                             @RequestParam(value = "roles", required = false) List<String> roles) {
        String combinedRoles = "USER";
        if (roles != null && !roles.isEmpty()) {
            // Nếu lỡ gửi lên có chứa ADMIN hoặc USER thì chỉ giữ lại duy nhất vai trò đó
            if (roles.contains("ADMIN")) {
                combinedRoles = "ADMIN";
            } else if (roles.contains("USER")) {
                combinedRoles = "USER";
            } else {
                combinedRoles = String.join(",", roles); // VD: "ORDER_MANAGER,CUSTOMER_SUPPORT"
            }
        }
        adminService.updateUserRole(userId, combinedRoles);
        return "redirect:/admin/dashboard";
    }
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'DELETE')")
    @PostMapping("/users/toggle-ban")
    public String toggleBan(@RequestParam String userId, @RequestParam(required = false) String reason) {
        adminService.toggleUserBan(userId, reason);
        return "redirect:/admin/dashboard";
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'DELETE')")
    @PostMapping("/users/delete")
    public String deleteUser(@RequestParam String userId) {
        adminService.deleteUser(userId);
        return "redirect:/admin/dashboard";
    }

    // ==================== CÁC CHỨC NĂNG QUẢN LÝ SẢN PHẨM ====================

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('PRODUCT', 'READ')")
    @GetMapping("/products")
    public String manageProducts(Principal principal, Model model) {
        String currentUserId = adminService.getUserIdFromPrincipal(principal);
        User currentUser = adminService.getCurrentUser(currentUserId);
        if (currentUser != null) {
            model.addAttribute("currentUser", currentUser);
        }

        List<Product> products = adminService.getAllProductsDesc();

        model.addAttribute("products", products);
        model.addAttribute("totalProducts", adminService.getTotalProductsCount());
        model.addAttribute("hotProducts", adminService.getHotProductsCount(products));
        model.addAttribute("apparelProducts", adminService.getApparelProductsCount(products));
        model.addAttribute("newProduct", new Product());

        return "admin-products";
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('PRODUCT', 'WRITE') or hasPermission('PRODUCT', 'EDIT_STOCK')")
    @PostMapping("/products/save")
    public String saveProduct(@ModelAttribute("newProduct") Product product,
                              @RequestParam(value = "sizeType", defaultValue = "FREESIZE") String sizeType,
                              @RequestParam(value = "customSizes", required = false) String customSizes,
                              Principal principal) {

        String userId = adminService.getUserIdFromPrincipal(principal);
        User currentUser = adminService.getCurrentUser(userId);

        adminService.saveOrUpdateProduct(product, sizeType, customSizes, currentUser);

        if (currentUser != null && "EMPLOYEE".equals(currentUser.getRole())) {
            return "redirect:/admin/products?success=stock_updated";
        }
        return "redirect:/admin/products?success=saved";
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('PRODUCT', 'DELETE')")
    @PostMapping("/products/delete/{id}")
    public String deleteProduct(@PathVariable("id") String id) {
        adminService.deleteProduct(id);
        return "redirect:/admin/products?success=deleted";
    }

    // ==================== CÁC CHỨC NĂNG QUẢN LÝ QUYỀN ====================

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'WRITE')")
    @PostMapping("/permissions/add")
    public String addNewPermission(@RequestParam String name, @RequestParam String description) {
        adminService.createNewPermission(name, description);
        return "redirect:/admin/dashboard?success=permission_created";
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'WRITE')")
    @PostMapping("/roles/assign-permission")
    public String assignPermissionToRole(@RequestParam String roleName, @RequestParam String permissionName) {
        adminService.toggleRolePermission(roleName, permissionName, true);
        return "redirect:/admin/dashboard?success=permission_assigned";
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'WRITE')")
    @PostMapping("/roles/remove-permission")
    public String removePermissionFromRole(@RequestParam String roleName, @RequestParam String permissionName) {
        adminService.removePermissionFromRole(roleName, permissionName);
        return "redirect:/admin/dashboard?success=permission_removed";
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasPermission('USER', 'WRITE')")
    @PostMapping("/api/roles/toggle-permission")
    @ResponseBody
    public String togglePermission(@RequestParam String roleName,
                                   @RequestParam String permissionName,
                                   @RequestParam boolean isGranted) {
        adminService.toggleRolePermission(roleName, permissionName, isGranted);
        return "OK";
    }

    // ==================== QUẢN LÝ WEBSOCKET TRÊN SERVER ====================

    @GetMapping("/sockets")
    public String monitorSockets() {
        return "admin-sockets";
    }

    @GetMapping("/api/sockets")
    @ResponseBody
    public List getActiveSockets() {
        return com.example.mywebsite.config.WebSocketEventListener.getAllActiveSessions();
    }

    // ==================== CÁC CHỨC NĂNG QUẢN LÝ ĐƠN HÀNG ====================

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('ORDER_MANAGER') or hasAuthority('ROLE_ORDER_MANAGER') or hasPermission('ORDER', 'READ')")
    @GetMapping("/orders")
    public String manageOrders(Principal principal, Model model) {
        String currentUserId = adminService.getUserIdFromPrincipal(principal);
        User currentUser = adminService.getCurrentUser(currentUserId);
        if (currentUser != null) {
            model.addAttribute("currentUser", currentUser);
        }

        // Lấy danh sách đơn hàng
        model.addAttribute("orders", adminService.getAllOrdersDesc());

        return "admin-orders"; // Trỏ tới file src/main/resources/templates/admin-orders.html
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('ORDER_MANAGER') or hasAuthority('ROLE_ORDER_MANAGER') or hasPermission('ORDER', 'WRITE')")
    @PostMapping("/orders/update-status")
    public String updateOrderStatus(@RequestParam("orderId") String orderId,
                                    @RequestParam("status") String status) {
        adminService.updateOrderStatus(orderId, status);
        return "redirect:/admin/orders?success=status_updated";
    }
    // ==================== CÁC CHỨC NĂNG HỖ TRỢ KHÁCH HÀNG (CHAT) ====================

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ROLE_ADMIN') or hasAuthority('CUSTOMER_SUPPORT') or hasAuthority('ROLE_CUSTOMER_SUPPORT')")
    @GetMapping("/chat")
    public String adminChatPage(Principal principal, Model model) {
        // 1. Lấy thông tin người dùng đang đăng nhập
        String currentUserId = adminService.getUserIdFromPrincipal(principal);
        User currentUser = adminService.getCurrentUser(currentUserId);
        if (currentUser != null) {
            model.addAttribute("currentUser", currentUser);
        }

        // 2. Trả về giao diện chat (Bạn phải đảm bảo đã có file admin-chat.html trong thư mục templates)
        return "admin-chat";
    }

}