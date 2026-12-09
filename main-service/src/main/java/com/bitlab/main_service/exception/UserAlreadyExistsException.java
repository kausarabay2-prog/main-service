package com.bitlab.main_service.exception;

/** Thrown when Keycloak already has a user with this username or email. Mapped to HTTP 409. */
public class UserAlreadyExistsException extends RuntimeException {
    public UserAlreadyExistsException(String username) {
        super("User already exists: " + username);
    }
}