package com.movie.catalog_service.service;

import com.movie.catalog_service.dto.request.CinemaRequest;
import com.movie.catalog_service.dto.response.CinemaResponse;
import com.movie.catalog_service.entity.Cinema;
import com.movie.catalog_service.exception.ResourceNotFoundException;
import com.movie.catalog_service.repository.CinemaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CinemaService {

    private final CinemaRepository cinemaRepository;

    @Transactional(readOnly = true)
    public List<CinemaResponse> list(String city) {
        var cinemas = StringUtils.hasText(city)
                ? cinemaRepository.findByActiveTrueAndCityIgnoreCaseOrderByNameAsc(city.trim())
                : cinemaRepository.findByActiveTrueOrderByCityAscNameAsc();
        return cinemas.stream().map(CinemaResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CinemaResponse getById(String id) {
        return CinemaResponse.from(find(id));
    }

    @Transactional
    public CinemaResponse create(CinemaRequest req) {
        Cinema c = Cinema.builder()
                .name(req.name().trim()).address(req.address().trim())
                .city(req.city().trim()).hotline(req.hotline())
                .build();
        return CinemaResponse.from(cinemaRepository.save(c));
    }

    @Transactional
    public CinemaResponse update(String id, CinemaRequest req) {
        Cinema c = find(id);
        c.setName(req.name().trim());
        c.setAddress(req.address().trim());
        c.setCity(req.city().trim());
        c.setHotline(req.hotline());
        return CinemaResponse.from(c);
    }

    /** Xóa mềm: rạp ngừng hoạt động, dữ liệu suất chiếu cũ vẫn giữ để tra cứu vé */
    @Transactional
    public void deactivate(String id) {
        find(id).setActive(false);
    }

    Cinema find(String id) {
        return cinemaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("rạp", id));
    }
}
