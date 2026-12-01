package com.example.ticket_reservation.service;

import com.example.ticket_reservation.dto.StatsResponse;

import com.example.ticket_reservation.model.Reservation;
import com.example.ticket_reservation.model.ReservationStatus;

import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.ReservationRepository;
import com.example.ticket_reservation.repository.UserRepository;

import com.example.ticket_reservation.dto.UserResponse;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;

    private final EventRepository eventRepository;

    private final ReservationRepository reservationRepository;

    public AdminService(
            UserRepository userRepository,
            EventRepository eventRepository,
            ReservationRepository reservationRepository) {

        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.reservationRepository = reservationRepository;
    }

    // Get all users
    public List<UserResponse> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(user -> new UserResponse(
                    user.getId(),
                    user.getUsername(),
                    user.getFullName(),
                    user.getRole().name()
                ))
                .toList();
    }

    // Get system statistics
    public StatsResponse getStatistics() {

        // Total number of users
        long totalUsers = userRepository.count();

        // Total number of events
        long totalEvents = eventRepository.count();

        // Get all reservations
        List<Reservation> reservations =
                reservationRepository.findAll();

        // Total number of reservations
        long totalReservations = reservations.size();

        // Count confirmed reservations
        long confirmedReservations = reservations.stream()
                .filter(reservation ->
                        reservation.getStatus()
                                == ReservationStatus.CONFIRMED
                )
                .count();

        // Count cancelled reservations
        long cancelledReservations = reservations.stream()
                .filter(reservation ->
                        reservation.getStatus()
                                == ReservationStatus.CANCELLED
                )
                .count();

        // Calculate total revenue from confirmed reservations
        double totalRevenue = reservations.stream()
                .filter(reservation ->
                        reservation.getStatus()
                                == ReservationStatus.CONFIRMED
                )
                .mapToDouble(Reservation::getAmount)
                .sum();

        // Return statistics
        return new StatsResponse(
                totalUsers,
                totalEvents,
                totalReservations,
                confirmedReservations,
                cancelledReservations,
                totalRevenue
        );
    }
}
