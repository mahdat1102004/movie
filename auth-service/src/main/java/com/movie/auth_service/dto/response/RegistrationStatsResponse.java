package com.movie.auth_service.dto.response;

import java.util.List;

public record RegistrationStatsResponse(long totalCustomers, List<MonthPoint> months) {
    public record MonthPoint(String month, long registrations) {
    }
}
