package com.movie.catalog_service.dto.request;

import jakarta.validation.constraints.*;

/**
 * Tạo phòng chiếu: hệ thống tự sinh lưới ghế rowCount x columnCount.
 * vipRows = số hàng VIP (tính từ giữa phòng ra sau), mặc định 0.
 */
public record RoomRequest(
        @NotBlank(message = "Mã rạp không được để trống") String cinemaId,
        @NotBlank(message = "Tên phòng không được để trống") @Size(max = 50) String name,
        @NotNull @Min(value = 3, message = "Tối thiểu 3 hàng") @Max(value = 26, message = "Tối đa 26 hàng (A-Z)") Integer rowCount,
        @NotNull @Min(value = 4, message = "Tối thiểu 4 ghế mỗi hàng") @Max(value = 30, message = "Tối đa 30 ghế mỗi hàng") Integer columnCount,
        @Min(0) Integer vipRows
) {
}
