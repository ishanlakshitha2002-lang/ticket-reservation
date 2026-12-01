package com.example.ticket_reservation.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpMethod;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    private final JsonAuthenticationEntryPoint authenticationEntryPoint;

    private final JsonAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            JsonAuthenticationEntryPoint authenticationEntryPoint,
            JsonAccessDeniedHandler accessDeniedHandler) {

        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            // Disable CSRF
            .csrf(csrf -> csrf.disable())

            // Stateless session management
            .sessionManagement(session ->
                    session.sessionCreationPolicy(
                            SessionCreationPolicy.STATELESS
                    )
            )

            // Custom JSON error handlers
            .exceptionHandling(exception -> exception
                    .authenticationEntryPoint(authenticationEntryPoint)
                    .accessDeniedHandler(accessDeniedHandler)
            )

            // API authorization rules
            .authorizeHttpRequests(auth -> auth

                    // Public authentication endpoints
                    .requestMatchers("/api/auth/**").permitAll()

                    // Event endpoints
                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/events",
                            "/api/events/**"
                    ).authenticated()

                    .requestMatchers(
                            HttpMethod.POST,
                            "/api/events"
                    ).hasAnyRole("ADMIN", "ORGANIZER")

                    .requestMatchers(
                            HttpMethod.PUT,
                            "/api/events/**"
                    ).hasAnyRole("ADMIN", "ORGANIZER")

                    .requestMatchers(
                            HttpMethod.DELETE,
                            "/api/events/**"
                    ).hasRole("ADMIN")

                    // Reservation endpoints
                    .requestMatchers(
                            HttpMethod.POST,
                            "/api/reservations"
                    ).hasRole("CUSTOMER")

                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/reservations/my"
                    ).hasRole("CUSTOMER")

                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/reservations"
                    ).hasAnyRole("ADMIN", "ORGANIZER")

                    .requestMatchers(
                            HttpMethod.DELETE,
                            "/api/reservations/**"
                    ).hasAnyRole("CUSTOMER", "ADMIN")

                    // Admin endpoints
                    .requestMatchers("/api/admin/**").hasRole("ADMIN")

                    // All other requests require authentication
                    .anyRequest().authenticated()
            )

            // Add JWT filter
            .addFilterBefore(
                    jwtAuthenticationFilter,
                    UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    // Password encoder
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Authentication manager
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {

        return configuration.getAuthenticationManager();
    }
}
