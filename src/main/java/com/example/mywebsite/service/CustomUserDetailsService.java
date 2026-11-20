package com.example.mywebsite.service;

import com.example.mywebsite.model.RolePermission;
import com.example.mywebsite.model.User;
import com.example.mywebsite.repository.RolePermissionRepository;
import com.example.mywebsite.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // 1. Tìm user trong database
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy người dùng: " + username));

        List<GrantedAuthority> authorities = new ArrayList<>();

        // 2. Lấy role của User (mặc định là USER nếu null)
        String rawRoleString = user.getRole();
        if (rawRoleString == null || rawRoleString.trim().isEmpty()) {
            rawRoleString = "USER";
        }

        // 3. Tách chuỗi theo dấu phẩy và nạp TẤT CẢ vai trò + quyền hạn chi tiết
        String[] roleArray = rawRoleString.split(",");
        for (String r : roleArray) {
            String roleName = r.trim();
            if (!roleName.isEmpty()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + roleName));
                authorities.add(new SimpleGrantedAuthority(roleName));

                // Lấy chi tiết các quyền (Permissions) của từng Role này từ Database
                List<RolePermission> permissions = rolePermissionRepository.findByRoleName(roleName);
                for (RolePermission rp : permissions) {
                    authorities.add(new SimpleGrantedAuthority(rp.getPermissionName()));
                }
            }
        }

        // 4. ĐƯA LỆNH RETURN RA NGOÀI VÒNG LẶP ĐỂ NẠP ĐỦ TẤT CẢ VAI TRÒ
        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),
                authorities
        );
    }
}