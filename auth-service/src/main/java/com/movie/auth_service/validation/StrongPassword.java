package com.movie.auth_service.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Size(min = 8, max = 64, message = "Mật khẩu phải từ 8 đến 64 ký tự")
@Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9])\\S+$",
        message = "Mật khẩu phải có chữ hoa, chữ thường, số, ký tự đặc biệt và không chứa khoảng trắng")
public @interface StrongPassword {
    String message() default "Mật khẩu chưa đủ mạnh";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
