package com.lpu.user_service.service;

import com.lpu.user_service.dto.AuthDtos;
import com.lpu.user_service.entity.User;
import com.lpu.user_service.repository.UserRepository;
import com.lpu.user_service.security.JwtUtil;
import com.lpu.user_service.security.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsServiceImpl userDetailsService;

    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail()))
            throw new RuntimeException("Email already registered");
        if (userRepository.existsByMobileNumber(req.getMobileNumber()))
            throw new RuntimeException("Mobile already registered");

        User u = new User();
        u.setFullName(req.getFullName());
        u.setEmail(req.getEmail());
        u.setPassword(passwordEncoder.encode(req.getPassword()));
        u.setMobileNumber(req.getMobileNumber());
        u.setRole(User.Role.ROLE_USER);
        u.setEnabled(true);
        User saved = userRepository.save(u);
        String token = jwtUtil.generateToken(userDetailsService.loadUserByUsername(saved.getEmail()));
        log.info("Registered user: {}", saved.getEmail());
        return new AuthDtos.AuthResponse(token, saved.getId(), saved.getEmail(),
                saved.getFullName(), saved.getRole().name(), "Registered successfully");
    }

    public AuthDtos.AuthResponse registerAdmin(AuthDtos.RegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail()))
            throw new RuntimeException("Email already registered");
        if (userRepository.existsByMobileNumber(req.getMobileNumber()))
            throw new RuntimeException("Mobile already registered");

        User u = new User();
        u.setFullName(req.getFullName());
        u.setEmail(req.getEmail());
        u.setPassword(passwordEncoder.encode(req.getPassword()));
        u.setMobileNumber(req.getMobileNumber());
        u.setRole(User.Role.ROLE_ADMIN);
        u.setEnabled(true);
        User saved = userRepository.save(u);
        String token = jwtUtil.generateToken(userDetailsService.loadUserByUsername(saved.getEmail()));
        log.info("Registered admin: {}", saved.getEmail());
        return new AuthDtos.AuthResponse(token, saved.getId(), saved.getEmail(),
                saved.getFullName(), saved.getRole().name(), "Admin registered successfully");
    }

    public AuthDtos.AuthResponse registerFirstAdmin(AuthDtos.RegisterRequest req) {
        long adminCount = userRepository.countByRole(User.Role.ROLE_ADMIN);
        if (adminCount > 0)
            throw new RuntimeException("An admin already exists. Use /register-admin with ADMIN JWT.");
        if (userRepository.existsByEmail(req.getEmail()))
            throw new RuntimeException("Email already registered");
        if (userRepository.existsByMobileNumber(req.getMobileNumber()))
            throw new RuntimeException("Mobile already registered");

        User u = new User();
        u.setFullName(req.getFullName());
        u.setEmail(req.getEmail());
        u.setPassword(passwordEncoder.encode(req.getPassword()));
        u.setMobileNumber(req.getMobileNumber());
        u.setRole(User.Role.ROLE_ADMIN);
        u.setEnabled(true);
        User saved = userRepository.save(u);
        String token = jwtUtil.generateToken(userDetailsService.loadUserByUsername(saved.getEmail()));
        log.info("First admin created: {}", saved.getEmail());
        return new AuthDtos.AuthResponse(token, saved.getId(), saved.getEmail(),
                saved.getFullName(), saved.getRole().name(), "First admin created successfully");
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.getEmail(), req.getPassword()));
        User u = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!u.isEnabled())
            throw new RuntimeException("Account is disabled. Contact admin.");
        String token = jwtUtil.generateToken(userDetailsService.loadUserByUsername(u.getEmail()));
        log.info("Login: {}", u.getEmail());
        return new AuthDtos.AuthResponse(token, u.getId(), u.getEmail(),
                u.getFullName(), u.getRole().name(), "Login successful");
    }

    public AuthDtos.UserProfileResponse getProfileFromToken(String token) {
        String email = jwtUtil.extractUsername(token);
        return getProfile(email);
    }

    public AuthDtos.UserProfileResponse getProfile(String email) {
        User u = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return new AuthDtos.UserProfileResponse(u.getId(), u.getFullName(), u.getEmail(),
                u.getMobileNumber(), u.getRole().name(), u.isEnabled(),
                u.getCreatedAt() != null ? u.getCreatedAt().toString() : "");
    }

    public AuthDtos.UserProfileResponse updateProfile(String email, AuthDtos.UpdateProfileRequest req) {
        User u = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (req.getFullName() != null && !req.getFullName().isBlank())
            u.setFullName(req.getFullName());
        if (req.getMobileNumber() != null && !req.getMobileNumber().isBlank()) {
            if (userRepository.existsByMobileNumber(req.getMobileNumber()) &&
                    !u.getMobileNumber().equals(req.getMobileNumber()))
                throw new RuntimeException("Mobile number already in use");
            u.setMobileNumber(req.getMobileNumber());
        }
        User saved = userRepository.save(u);
        log.info("Profile updated for: {}", email);
        return new AuthDtos.UserProfileResponse(saved.getId(), saved.getFullName(), saved.getEmail(),
                saved.getMobileNumber(), saved.getRole().name(), saved.isEnabled(),
                saved.getCreatedAt() != null ? saved.getCreatedAt().toString() : "");
    }

    public String forgotPassword(AuthDtos.ForgotPasswordRequest req) {
        User u = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new RuntimeException("No account found with email: " + req.getEmail()));
        String resetToken = jwtUtil.generateToken(userDetailsService.loadUserByUsername(u.getEmail()));
        log.info("Password reset requested for: {}", u.getEmail());
        return resetToken;
    }

    public String resetPassword(AuthDtos.ResetPasswordRequest req) {
        if (!req.getNewPassword().equals(req.getConfirmPassword()))
            throw new RuntimeException("Passwords do not match");
        User u = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));
        u.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(u);
        log.info("Password reset for: {}", u.getEmail());
        return "Password updated successfully";
    }

    public String updatePassword(String email, AuthDtos.UpdatePasswordRequest req) {
        User u = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!passwordEncoder.matches(req.getCurrentPassword(), u.getPassword()))
            throw new RuntimeException("Current password is incorrect");
        u.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(u);
        log.info("Password updated for: {}", email);
        return "Password updated successfully";
    }

    // Admin operations

    public List<AuthDtos.UserProfileResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(u -> new AuthDtos.UserProfileResponse(u.getId(), u.getFullName(), u.getEmail(),
                        u.getMobileNumber(), u.getRole().name(), u.isEnabled(),
                        u.getCreatedAt() != null ? u.getCreatedAt().toString() : ""))
                .collect(Collectors.toList());
    }

    public AuthDtos.UserProfileResponse getUserById(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        return new AuthDtos.UserProfileResponse(u.getId(), u.getFullName(), u.getEmail(),
                u.getMobileNumber(), u.getRole().name(), u.isEnabled(),
                u.getCreatedAt() != null ? u.getCreatedAt().toString() : "");
    }

    public String deleteUser(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        userRepository.delete(u);
        log.info("User deleted. ID: {}", id);
        return "User deleted successfully";
    }

    public AuthDtos.UserProfileResponse toggleUserStatus(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        u.setEnabled(!u.isEnabled());
        User saved = userRepository.save(u);
        log.info("User {} status toggled to: {}", id, saved.isEnabled());
        return new AuthDtos.UserProfileResponse(saved.getId(), saved.getFullName(), saved.getEmail(),
                saved.getMobileNumber(), saved.getRole().name(), saved.isEnabled(),
                saved.getCreatedAt() != null ? saved.getCreatedAt().toString() : "");
    }

    public long getUserCount() {
        return userRepository.count();
    }

    public List<AuthDtos.UserProfileResponse> searchByEmail(String keyword) {
        return userRepository.findByEmailContainingIgnoreCase(keyword).stream()
                .map(u -> new AuthDtos.UserProfileResponse(u.getId(), u.getFullName(), u.getEmail(),
                        u.getMobileNumber(), u.getRole().name(), u.isEnabled(),
                        u.getCreatedAt() != null ? u.getCreatedAt().toString() : ""))
                .collect(Collectors.toList());
    }
}
