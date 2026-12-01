package com.example.ticket_reservation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ReservationRequest(

    @NotBlank(message = "Event ID is required")
    String eventId,

    @NotNull(message = "Number of seats is required")
    @Min(value = 1, message = "At least 1 seat must be reserved")
    @Max(value = 10, message = "Maximum 10 seats can be reserved at once")
    Integer seats

) {
}
