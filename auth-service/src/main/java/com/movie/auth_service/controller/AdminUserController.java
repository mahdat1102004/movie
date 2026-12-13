package com.movie.auth_service.controller;

import com.movie.auth_service.dto.response.RegistrationStatsResponse;
import com.movie.auth_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/auth/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final UserRepository userRepository;

    @GetMapping("/registrations")
    public RegistrationStatsResponse registrations(@RequestParam(defaultValue = "24") int months) {
        int span = Math.min(Math.max(months, 1), 60);
        YearMonth current = YearMonth.now();
        YearMonth first = current.minusMonths(span - 1L);
        Map<YearMonth, Long> counts = userRepository.findCustomerCreatedAtSince(first.atDay(1).atStartOfDay())
                .stream()
                .collect(Collectors.groupingBy(YearMonth::from, Collectors.counting()));
        List<RegistrationStatsResponse.MonthPoint> points = new ArrayList<>();
        for (YearMonth m = first; !m.isAfter(current); m = m.plusMonths(1)) {
            points.add(new RegistrationStatsResponse.MonthPoint(m.toString(), counts.getOrDefault(m, 0L)));
        }
        return new RegistrationStatsResponse(userRepository.countCustomers(), points);
    }
}
