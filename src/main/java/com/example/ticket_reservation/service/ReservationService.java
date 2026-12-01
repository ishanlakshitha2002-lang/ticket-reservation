package com.example.ticket_reservation.service;

import com.example.ticket_reservation.dto.ReservationRequest;
import com.example.ticket_reservation.dto.ReservationResponse;

import com.example.ticket_reservation.exception.ApiException;

import com.example.ticket_reservation.model.Event;
import com.example.ticket_reservation.model.Reservation;
import com.example.ticket_reservation.model.ReservationStatus;

import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.ReservationRepository;

import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Service;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.List;
import java.util.UUID;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;

    private final EventRepository eventRepository;

    private final MongoTemplate mongoTemplate;

    public ReservationService(
            ReservationRepository reservationRepository,
            EventRepository eventRepository,
            MongoTemplate mongoTemplate) {

        this.reservationRepository = reservationRepository;
        this.eventRepository = eventRepository;
        this.mongoTemplate = mongoTemplate;
    }

    // Create a reservation
    public ReservationResponse createReservation(
            ReservationRequest request,
            String customer) {

        // Atomically decrease available seats
        Query query = new Query(
                Criteria.where("_id").is(request.eventId())
                        .and("availableSeats").gte(request.seats())
        );

        Update update = new Update()
                .inc("availableSeats", -request.seats());

        Event event = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                Event.class
        );

        // Check whether the event exists and has enough seats
        if (event == null) {

            boolean eventExists =
                    eventRepository.existsById(request.eventId());

            if (!eventExists) {

                throw new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Event not found"
                );
            }

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Not enough available seats"
            );
        }

        // Calculate total reservation amount
        double amount = event.getTicketPrice() * request.seats();

        // Create reservation
        Reservation reservation = new Reservation();

        reservation.setReservationCode(
            "TKT-" + UUID.randomUUID()
                    .toString()
                    .substring(0, 8)
                    .toUpperCase()
        );

        reservation.setCustomer(customer);

        reservation.setEventId(event.getId());

        reservation.setSeats(request.seats());

        reservation.setAmount(amount);

        reservation.setStatus(ReservationStatus.CONFIRMED);

        // Save reservation
        Reservation savedReservation =
                reservationRepository.save(reservation);

        return mapToResponse(savedReservation);
    }

    // Get reservations made by a customer
    public List<ReservationResponse> getMyReservations(
            String customer) {

        return reservationRepository.findByCustomer(customer)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get all reservations
    public List<ReservationResponse> getAllReservations() {

        return reservationRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }


    // Get reservation by ID
    public ReservationResponse getReservationById(String id) {

        Reservation reservation = findReservationById(id);

        return mapToResponse(reservation);
    }

    // Cancel a reservation
    public ReservationResponse cancelReservation(
            String id,
            String customer,
            boolean isAdmin) {

        Reservation reservation = findReservationById(id);

        // Check reservation ownership
        if (!isAdmin && !reservation.getCustomer().equals(customer)) {

            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You cannot cancel another customer's reservation"
            );
        }

        // Check whether reservation is already cancelled
        if (reservation.getStatus() == ReservationStatus.CANCELLED) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation is already cancelled"
            );
        }

        // Restore the reserved seats atomically
        Query query = new Query(
                Criteria.where("_id").is(reservation.getEventId())
                        .and("availableSeats").lte(
                                Integer.MAX_VALUE - reservation.getSeats()
                        )
        );

        Update update = new Update()
                .inc("availableSeats", reservation.getSeats());

        Event event = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                Event.class
        );

        if (event == null) {

            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "Event not found or seats could not be restored"
            );
        }

        reservation.setStatus(ReservationStatus.CANCELLED);

        Reservation updatedReservation =
                reservationRepository.save(reservation);

        return mapToResponse(updatedReservation);
    }


    // Get all reservations for a specific event
    public List<ReservationResponse> getEventReservations(
            String eventId) {

        return reservationRepository.findByEventId(eventId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Find reservation or throw exception
    private Reservation findReservationById(String id) {

        return reservationRepository.findById(id)
                .orElseThrow(() ->
                        new ApiException(
                                HttpStatus.NOT_FOUND,
                                "Reservation not found"
                        )
                );
    }

    // Convert Reservation model into ReservationResponse DTO
    private ReservationResponse mapToResponse(
            Reservation reservation) {

        return new ReservationResponse(
                reservation.getId(),
                reservation.getReservationCode(),
                reservation.getCustomer(),
                reservation.getEventId(),
                reservation.getSeats(),
                reservation.getAmount(),
                reservation.getStatus()
        );
    }
}
