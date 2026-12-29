package com.nova.auth.dto;

public record RegistrationResponse(AuthResponse session, boolean emailVerificationRequired, String message) {}
