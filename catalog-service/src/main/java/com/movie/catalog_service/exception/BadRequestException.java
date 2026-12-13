package com.movie.catalog_service.exception;

/** Lỗi nghiệp vụ (trùng lịch, dữ liệu không hợp lệ...) — trả về HTTP 400 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
