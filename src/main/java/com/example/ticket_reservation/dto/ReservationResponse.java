package com.example.ticket_reservation.dto;

import com.example.ticket_reservation.model.ReservationStatus;

public record ReservationResponse(

    String id,
    String reservationCode,
    String customer,
    String eventId,
    Integer seats,
    Double amount,
    ReservationStatus status

) {
}
