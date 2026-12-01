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
            .csrf(csrf -> csrf.disable())

            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
            )

            .authorizeHttpRequests(auth -> auth

                // Public frontend files
                .requestMatchers(
                    "/",
                    "/index.html",
                    "/assets/**",
                    "/favicon.ico"
                ).permitAll()

                // Public authentication endpoints
                .requestMatchers("/api/auth/**").permitAll()

                // Public event viewing
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/events",
                    "/api/events/**"
                ).permitAll()

                // Event management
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

                // Reservation management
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
                    HttpMethod.PUT,
                    "/api/reservations/**"
                ).hasAnyRole("CUSTOMER", "ADMIN")

                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/reservations/**"
                ).hasAnyRole("CUSTOMER", "ADMIN")

                // Admin endpoints
                .requestMatchers("/api/admin/**").hasRole("ADMIN")

                // Other requests require authentication
                .anyRequest().authenticated()
            )

            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {

        return configuration.getAuthenticationManager();
    }
}