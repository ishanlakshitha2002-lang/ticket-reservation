package com.example.ticket_reservation.service;

import com.example.ticket_reservation.dto.EventRequest;
import com.example.ticket_reservation.dto.EventResponse;

import com.example.ticket_reservation.exception.ApiException;

import com.example.ticket_reservation.model.Event;

import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.ReservationRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final ReservationRepository reservationRepository;

    public EventService(
            EventRepository eventRepository,
            ReservationRepository reservationRepository) {

        this.eventRepository = eventRepository;
        this.reservationRepository = reservationRepository;
    }

    // Create a new event
    public EventResponse createEvent(
            EventRequest request,
            String organizer) {

        Event event = new Event();

        event.setName(request.name());
        event.setDescription(request.description());
        event.setVenue(request.venue());
        event.setEventDate(request.eventDate());
        event.setTotalSeats(request.totalSeats());
        event.setAvailableSeats(request.totalSeats());
        event.setTicketPrice(request.ticketPrice());
        event.setOrganizer(organizer);

        Event savedEvent = eventRepository.save(event);

        return mapToResponse(savedEvent);
    }

    // Get all events
    public List<EventResponse> getAllEvents() {

        return eventRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get event by ID
    public EventResponse getEventById(String id) {

        Event event = findEventById(id);

        return mapToResponse(event);
    }

    // Search events by name
    public List<EventResponse> searchEvents(String name) {

        return eventRepository
                .findByNameContainingIgnoreCase(name)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get events created by a specific organizer
    public List<EventResponse> getMyEvents(String organizer) {

        return eventRepository.findByOrganizer(organizer)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Update an existing event
    public EventResponse updateEvent(
            String id,
            EventRequest request,
            String organizer) {

        return updateEvent(id, request, organizer, false);
    }

    // Update event with Admin permission support
    public EventResponse updateEvent(
            String id,
            EventRequest request,
            String organizer,
            boolean isAdmin) {

        Event event = findEventById(id);

        // Only the owner or an Admin can update the event
        if (!isAdmin && !event.getOrganizer().equals(organizer)) {

            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You cannot update another organizer's event"
            );
        }

        // Calculate already reserved seats
        int reservedSeats =
                event.getTotalSeats() - event.getAvailableSeats();

        if (request.totalSeats() < reservedSeats) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Total seats cannot be less than already reserved seats"
            );
        }

        event.setName(request.name());
        event.setDescription(request.description());
        event.setVenue(request.venue());
        event.setEventDate(request.eventDate());
        event.setTotalSeats(request.totalSeats());

        event.setAvailableSeats(
                request.totalSeats() - reservedSeats
        );

        event.setTicketPrice(request.ticketPrice());

        Event updatedEvent = eventRepository.save(event);

        return mapToResponse(updatedEvent);
    }

    // Delete an event
    public void deleteEvent(String id) {

        Event event = findEventById(id);

        // Prevent deleting events that have reservations
        if (reservationRepository.existsByEventId(id)) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Cannot delete this event because reservations exist"
            );
        }

        eventRepository.delete(event);
    }

    // Find event or throw exception
    private Event findEventById(String id) {

        return eventRepository.findById(id)
                .orElseThrow(() ->
                        new ApiException(
                                HttpStatus.NOT_FOUND,
                                "Event not found"
                        )
                );
    }

    // Convert Event model into EventResponse DTO
    private EventResponse mapToResponse(Event event) {

        return new EventResponse(
                event.getId(),
                event.getName(),
                event.getDescription(),
                event.getVenue(),
                event.getEventDate(),
                event.getTotalSeats(),
                event.getAvailableSeats(),
                event.getTicketPrice(),
                event.getOrganizer()
        );
    }
}