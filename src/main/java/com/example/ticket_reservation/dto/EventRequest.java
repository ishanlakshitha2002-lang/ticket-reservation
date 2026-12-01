package com.example.ticket_reservation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public record EventRequest(

    @NotBlank(message = "Event name is required")
    String name,

    @NotBlank(message = "Event description is required")
    String description,

    @NotBlank(message = "Venue is required")
    String venue,

    @NotNull(message = "Event date is required")
    @Future(message = "Event date must be in the future")
    LocalDateTime eventDate,

    @NotNull(message = "Total seats are required")
    @Positive(message = "Total seats must be greater than zero")
    Integer totalSeats,

    @NotNull(message = "Ticket price is required")
    @DecimalMin(value = "0.0", message = "Ticket price cannot be negative")
    Double ticketPrice

) {
}
