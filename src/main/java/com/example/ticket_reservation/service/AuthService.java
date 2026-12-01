package com.example.ticket_reservation.service;

import com.example.ticket_reservation.dto.AuthResponse;
import com.example.ticket_reservation.dto.LoginRequest;
import com.example.ticket_reservation.dto.RegisterRequest;
import com.example.ticket_reservation.dto.UserResponse;

import com.example.ticket_reservation.exception.ApiException;

import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Role;

import com.example.ticket_reservation.repository.UserRepository;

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

    private final PasswordEncoder passwordEncoder;

    private final AuthenticationManager authenticationManager;

    private final JwtService jwtService;

    private final long jwtExpirationMs;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        @Value("${app.jwt.expiration-ms}") long jwtExpirationMs) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.jwtExpirationMs = jwtExpirationMs;
    }

    // Register a new customer
    public UserResponse register(RegisterRequest request) {

        // Check whether username already exists
        if (userRepository.findByUsername(request.username()).isPresent()) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Username already exists"
            );
        }

        // Public registration is allowed only for customers
        if (request.role() != Role.CUSTOMER) {

            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Public registration is only allowed for CUSTOMER role"
            );
        }

        // Create a new user
        AppUser user = new AppUser();

        user.setUsername(request.username());

        // Encrypt password using BCrypt
        user.setPassword(
                passwordEncoder.encode(request.password())
        );

        user.setFullName(request.fullName());

        user.setRole(Role.CUSTOMER);

        // Save user in MongoDB
        AppUser savedUser = userRepository.save(user);

        // Return user details without password
        return new UserResponse(
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getFullName(),
                savedUser.getRole().name()
        );
    }

    // Login an existing user
    public AuthResponse login(LoginRequest request) {

        try {

            // Authenticate username and password
            Authentication authentication =
                    authenticationManager.authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    request.username(),
                                    request.password()
                            )
                    );

            // Get authenticated user details
            UserDetails userDetails =
                    (UserDetails) authentication.getPrincipal();

            // Generate JWT token
            String token = jwtService.generateToken(userDetails);

            // Get user information from MongoDB
            AppUser user = userRepository.findByUsername(
                    request.username()
            ).orElseThrow(() ->
                    new ApiException(
                            HttpStatus.NOT_FOUND,
                            "User not found"
                    )
            );

            // Return JWT token and user details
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
}
