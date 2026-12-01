package com.example.ticket_reservation.service;

import com.example.ticket_reservation.dto.AuthResponse;
import com.example.ticket_reservation.dto.LoginRequest;
import com.example.ticket_reservation.dto.RegisterRequest;
import com.example.ticket_reservation.dto.UserResponse;
import com.example.ticket_reservation.dto.UserUpdateRequest;

import com.example.ticket_reservation.exception.ApiException;

import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.ReservationStatus;
import com.example.ticket_reservation.model.Role;

import com.example.ticket_reservation.repository.UserRepository;
import com.example.ticket_reservation.repository.ReservationRepository;

import com.example.ticket_reservation.security.JwtService;

import org.springframework.http.HttpStatus;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final long jwtExpirationMs;

    public AuthService(
            UserRepository userRepository,
            ReservationRepository reservationRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            @Value("${app.jwt.expiration-ms}") long jwtExpirationMs) {

        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.jwtExpirationMs = jwtExpirationMs;
    }

    // Register a new customer
    public UserResponse register(RegisterRequest request) {

        if (userRepository.findByUsername(request.username()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Username already exists"
            );
        }

        if (request.role() != Role.CUSTOMER) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Public registration is only allowed for CUSTOMER role"
            );
        }

        AppUser user = new AppUser();

        user.setUsername(request.username());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setRole(Role.CUSTOMER);

        AppUser savedUser = userRepository.save(user);

        return toUserResponse(savedUser);
    }

    // Login an existing user
    public AuthResponse login(LoginRequest request) {

        try {

            Authentication authentication =
                    authenticationManager.authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    request.username(),
                                    request.password()
                            )
                    );

            UserDetails userDetails =
                    (UserDetails) authentication.getPrincipal();

            String token = jwtService.generateToken(userDetails);

            AppUser user = userRepository.findByUsername(
                    request.username()
            ).orElseThrow(() ->
                    new ApiException(
                            HttpStatus.NOT_FOUND,
                            "User not found"
                    )
            );

            return new AuthResponse(
                    token,
                    "Bearer",
                    jwtExpirationMs,
                    user.getUsername(),
                    user.getFullName(),
                    user.getRole().name()
            );

        } catch (BadCredentialsException ex) {

            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid username or password"
            );
        }
    }

    // Update an existing user (ADMIN)
    public UserResponse updateUser(
            String userId,
            UserUpdateRequest request) {

        AppUser user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ApiException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        user.setFullName(request.fullName());
        user.setRole(request.role());

        // Update password only when a new password is provided
        if (request.password() != null
                && !request.password().isBlank()) {

            user.setPassword(
                    passwordEncoder.encode(request.password())
            );
        }

        AppUser updatedUser = userRepository.save(user);

        return toUserResponse(updatedUser);
    }

    // Delete a user (ADMIN)
    public void deleteUser(
            String userId,
            String currentUsername) {

        AppUser user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ApiException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        // Prevent an admin from deleting their own account
        if (user.getUsername().equals(currentUsername)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You cannot delete your own account"
            );
        }

        // Prevent deletion when the user has confirmed reservations
        boolean hasConfirmedReservations =
                reservationRepository.existsByCustomerAndStatus(
                        user.getUsername(),
                        ReservationStatus.CONFIRMED
                );

        if (hasConfirmedReservations) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Cannot delete user because confirmed reservations exist"
            );
        }

        userRepository.delete(user);
    }

    // Convert AppUser into UserResponse
    private UserResponse toUserResponse(AppUser user) {

        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole().name()
        );
    }
}