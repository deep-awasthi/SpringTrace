package io.springtrace.samples.model;

public record UserRequest(
        String username,
        String email,
        String password, // Sensitive field
        String token,    // Sensitive field
        String creditCard, // Sensitive field
        String role
) {}
