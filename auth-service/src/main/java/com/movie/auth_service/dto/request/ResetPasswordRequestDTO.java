package com.movie.auth_service.dto.request;

import com.movie.auth_service.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequestDTO {
    @NotBlank(message = "Link đặt lại mật khẩu không hợp lệ")
    @Size(max = 128, message = "Link đặt lại mật khẩu không hợp lệ")
    private String token;

    @NotBlank(message = "Mật khẩu không được để trống")
    @StrongPassword
    private String newPassword;

    @NotBlank(message = "Vui lòng nhập lại mật khẩu")
    private String confirmPassword;
}
