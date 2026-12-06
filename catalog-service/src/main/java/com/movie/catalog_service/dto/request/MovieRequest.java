package com.movie.catalog_service.dto.request;

import com.movie.catalog_service.entity.MovieStatus;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record MovieRequest(
        @NotBlank(message = "Tên phim không được để trống")
        @Size(max = 255) String title,
        @Size(max = 100) String genre,
        @NotNull(message = "Thời lượng không được để trống")
        @Min(value = 30, message = "Thời lượng tối thiểu 30 phút")
        @Max(value = 300, message = "Thời lượng tối đa 300 phút") Integer duration,
        LocalDate releaseDate,
        @Size(max = 50) String country,
        @Size(max = 50) String language,
        @Pattern(regexp = "^(P|K|T13|T16|T18)?$", message = "Phân loại tuổi phải là P, K, T13, T16 hoặc T18")
        String ageRating,
        @Size(max = 100) String director,
        @Size(max = 255) String actors,
        String description,
        @Size(max = 500) String posterUrl,
        @Size(max = 500) String trailerUrl,
        MovieStatus status
) {
}
