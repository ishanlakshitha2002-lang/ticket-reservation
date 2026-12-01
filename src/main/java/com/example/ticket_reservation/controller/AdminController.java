package com.example.ticket_reservation.controller;

import com.example.ticket_reservation.dto.StatsResponse;
import com.example.ticket_reservation.dto.UserResponse;
import com.example.ticket_reservation.service.AdminService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    // Get all users
    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(
                adminService.getAllUsers()
        );
    }

    // Get system statistics
    @GetMapping("/stats")
    public ResponseEntity<StatsResponse> getStatistics() {
        return ResponseEntity.ok(
                adminService.getStatistics()
        );
    }
}
