package com.movie.auth_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
public class LoginRequestDTO {
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @jakarta.validation.constraints.Size(max = 100, message = "Tên đăng nhập quá dài")
    private String userName;

    @NotBlank(message = "Mật khẩu không được để trống")
    @jakarta.validation.constraints.Size(max = 64, message = "Mật khẩu quá dài")
    private String password;
}
