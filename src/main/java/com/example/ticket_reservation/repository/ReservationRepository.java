package com.example.ticket_reservation.repository;

import com.example.ticket_reservation.model.Reservation;
import com.example.ticket_reservation.model.ReservationStatus;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ReservationRepository extends MongoRepository<Reservation, String> {

    List<Reservation> findByCustomer(String customer);

    List<Reservation> findByEventId(String eventId);

    boolean existsByEventId(String eventId);

    boolean existsByCustomerAndStatus(String customer, ReservationStatus status);
}