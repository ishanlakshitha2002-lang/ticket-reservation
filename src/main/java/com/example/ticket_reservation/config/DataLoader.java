package com.example.ticket_reservation.config;

import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Event;
import com.example.ticket_reservation.model.Role;
import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.UserRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

@Configuration
public class DataLoader {

    @Bean
    CommandLineRunner loadData(
            UserRepository userRepository,
            EventRepository eventRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {

            if (userRepository.count() == 0) {

                AppUser admin = new AppUser(
                        null,
                        "admin",
                        passwordEncoder.encode("admin123"),
                        "System Administrator",
                        Role.ADMIN
                );

                AppUser organizer = new AppUser(
                        null,
                        "organizer",
                        passwordEncoder.encode("organizer123"),
                        "Event Organizer",
                        Role.ORGANIZER
                );

                AppUser customer = new AppUser(
                        null,
                        "customer",
                        passwordEncoder.encode("customer123"),
                        "Test Customer",
                        Role.CUSTOMER
                );

                userRepository.save(admin);
                userRepository.save(organizer);
                userRepository.save(customer);
            }

            if (eventRepository.count() == 0) {

                Event event = new Event(
                        null,
                        "Music Concert",
                        "Live music concert",
                        "Colombo",
                        LocalDateTime.now().plusDays(30),
                        100,
                        100,
                        2500.00,
                        "organizer"
                );

                eventRepository.save(event);
            }
        };
    }
}