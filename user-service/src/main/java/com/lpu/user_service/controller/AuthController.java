package com.lpu.user_service.controller;

import com.lpu.user_service.dto.ApiResponse;
import com.lpu.user_service.dto.AuthDtos;
import com.lpu.user_service.security.JwtUtil;
import com.lpu.user_service.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth & Users", description = "Registration, Login, Profile, Password management, Admin user operations")
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;

    @PostMapping("/register")
    @Operation(summary = "Register a new user")
    public ResponseEntity<ApiResponse<AuthDtos.AuthResponse>> register(
            @Valid @RequestBody AuthDtos.RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Registered successfully", userService.register(req)));
    }

    @PostMapping("/register-first-admin")
    @Operation(summary = "Create first admin (only works if no admin exists)")
    public ResponseEntity<ApiResponse<AuthDtos.AuthResponse>> registerFirstAdmin(
            @Valid @RequestBody AuthDtos.RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Admin registered", userService.registerFirstAdmin(req)));
    }

    @PostMapping("/register-admin")
    @Operation(summary = "Register admin (requires existing ADMIN JWT)")
    public ResponseEntity<ApiResponse<AuthDtos.AuthResponse>> registerAdmin(
            @Valid @RequestBody AuthDtos.RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Admin registered", userService.registerAdmin(req)));
    }

    @PostMapping("/login")
    @Operation(summary = "Login and receive JWT token")
    public ResponseEntity<ApiResponse<AuthDtos.AuthResponse>> login(
            @Valid @RequestBody AuthDtos.LoginRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Login successful", userService.login(req)));
    }

    @GetMapping("/profile")
    @Operation(summary = "Get own profile (requires JWT)")
    public ResponseEntity<ApiResponse<AuthDtos.UserProfileResponse>> profile(
            @RequestHeader("Authorization") String authHeader) {
        String token = authHeader.replace("Bearer ", "");
        return ResponseEntity.ok(ApiResponse.success("Profile fetched", userService.getProfileFromToken(token)));
    }

    @PutMapping("/update-profile")
    @Operation(summary = "Update own profile (requires JWT)")
    public ResponseEntity<ApiResponse<AuthDtos.UserProfileResponse>> updateProfile(
            @RequestHeader("Authorization") String authHeader,
            @RequestBody AuthDtos.UpdateProfileRequest req) {
        String email = jwtUtil.extractUsername(authHeader.substring(7));
        return ResponseEntity.ok(ApiResponse.success("Profile updated", userService.updateProfile(email, req)));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Forgot password - returns reset token")
    public ResponseEntity<ApiResponse<String>> forgotPassword(
            @Valid @RequestBody AuthDtos.ForgotPasswordRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Reset token generated", userService.forgotPassword(req)));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password with email and new password")
    public ResponseEntity<ApiResponse<String>> resetPassword(
            @Valid @RequestBody AuthDtos.ResetPasswordRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Done", userService.resetPassword(req)));
    }

    @PutMapping("/update-password")
    @Operation(summary = "Change password (requires JWT + current password)")
    public ResponseEntity<ApiResponse<String>> updatePassword(
            @RequestHeader("Authorization") String authHeader,
            @Valid @RequestBody AuthDtos.UpdatePasswordRequest req) {
        String email = jwtUtil.extractUsername(authHeader.substring(7));
        return ResponseEntity.ok(ApiResponse.success("Done", userService.updatePassword(email, req)));
    }

    // Admin endpoints

    @GetMapping("/users")
    @Operation(summary = "Get all users (admin)")
    public ResponseEntity<ApiResponse<List<AuthDtos.UserProfileResponse>>> getAllUsers() {
        return ResponseEntity.ok(ApiResponse.success("Fetched", userService.getAllUsers()));
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Get user by ID (admin)")
    public ResponseEntity<ApiResponse<AuthDtos.UserProfileResponse>> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Fetched", userService.getUserById(id)));
    }

    @DeleteMapping("/users/{id}")
    @Operation(summary = "Delete user (admin)")
    public ResponseEntity<ApiResponse<String>> deleteUser(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(userService.deleteUser(id), null));
    }

    @PutMapping("/users/{id}/toggle-status")
    @Operation(summary = "Enable or disable a user account (admin)")
    public ResponseEntity<ApiResponse<AuthDtos.UserProfileResponse>> toggleStatus(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Status toggled", userService.toggleUserStatus(id)));
    }

    @GetMapping("/users/count")
    @Operation(summary = "Get total user count (admin)")
    public ResponseEntity<ApiResponse<Long>> userCount() {
        return ResponseEntity.ok(ApiResponse.success("Fetched", userService.getUserCount()));
    }

    @GetMapping("/users/search")
    @Operation(summary = "Search users by email keyword (admin)")
    public ResponseEntity<ApiResponse<List<AuthDtos.UserProfileResponse>>> searchUsers(
            @RequestParam String email) {
        return ResponseEntity.ok(ApiResponse.success("Fetched", userService.searchByEmail(email)));
    }
}