package com.movie.catalog_service.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String resource, String id) {
        super("Không tìm thấy " + resource + " với id: " + id);
    }
}
