package com.example.ticket_reservation.dto;

import com.example.ticket_reservation.model.Role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserUpdateRequest(

    @NotBlank(message = "Full name is required")
    String fullName,

    @NotNull(message = "Role is required")
    Role role,

    @Size(min = 6, message = "Password must contain at least 6 characters")
    String password

) {
}