package com.movie.catalog_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CinemaRequest(
        @NotBlank(message = "Tên rạp không được để trống") @Size(max = 100) String name,
        @NotBlank(message = "Địa chỉ không được để trống") @Size(max = 255) String address,
        @NotBlank(message = "Thành phố không được để trống") @Size(max = 50) String city,
        @Size(max = 20) String hotline
) {
}
