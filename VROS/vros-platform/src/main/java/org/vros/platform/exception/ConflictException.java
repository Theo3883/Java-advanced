package org.vros.platform.exception;

public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }

    public static ConflictException emailInUse(String email) {
        return new ConflictException("Email already in use: " + email);
    }
}
