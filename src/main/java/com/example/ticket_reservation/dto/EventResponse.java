package com.example.ticket_reservation.dto;

import java.time.LocalDateTime;

public record EventResponse(

    String id,
    String name,
    String description,
    String venue,
    LocalDateTime eventDate,
    Integer totalSeats,
    Integer availableSeats,
    Double ticketPrice,
    String organizer

) {
}
