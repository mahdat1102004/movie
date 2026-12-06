package com.movie.booking_service.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String what, String id) {
        super("Không tìm thấy " + what + ": " + id);
    }
}
