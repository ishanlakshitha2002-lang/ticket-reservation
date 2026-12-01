package com.example.ticket_reservation.controller;

import com.example.ticket_reservation.dto.UserResponse;
import com.example.ticket_reservation.dto.UserUpdateRequest;
import com.example.ticket_reservation.service.AdminService;
import com.example.ticket_reservation.service.AuthService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final AuthService authService;

    public AdminController(
            AdminService adminService,
            AuthService authService) {

        this.adminService = adminService;
        this.authService = authService;
    }

    // Get all users
    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> getAllUsers() {

        return ResponseEntity.ok(adminService.getAllUsers());
    }

    // Update user details
    @PutMapping("/users/{id}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable String id,
            @Valid @RequestBody UserUpdateRequest request) {

        return ResponseEntity.ok(
                authService.updateUser(id, request)
        );
    }

    // Delete a user
    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable String id,
            Authentication authentication) {

        authService.deleteUser(
                id,
                authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }

    // Get admin dashboard statistics
    @GetMapping("/stats")
    public ResponseEntity<?> getStatistics() {

        return ResponseEntity.ok(adminService.getStatistics());
    }
}