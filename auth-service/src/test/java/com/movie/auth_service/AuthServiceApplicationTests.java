package com.movie.auth_service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.auth_service.repository.PasswordResetTokenRepository;
import com.movie.auth_service.repository.RefreshTokenRepository;
import com.movie.auth_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestMailConfig.class)
class AuthServiceApplicationTests {
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired PasswordResetTokenRepository resetTokenRepository;
    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired TestMailConfig.RecordingMailService mailService;

    @BeforeEach
    void setUp() {
        resetTokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
        mailService.sent().clear();
    }

    Map<String, Object> form() {
        Map<String, Object> m = new HashMap<>();
        m.put("fullName", "Nguyễn Văn An");
        m.put("birthDate", LocalDate.now().minusYears(20).toString());
        m.put("phone", "0912345678");
        m.put("userName", "nguyenan");
        m.put("email", "An@Example.com");
        m.put("password", "Matkhau@123");
        m.put("confirmPassword", "Matkhau@123");
        m.put("acceptTerms", true);
        return m;
    }

    ResultActions call(String path, Object body) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/" + path).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    @Test
    void dangKy_hopLe_luuDuThongTin_vaMaHoaMatKhau() throws Exception {
        call("register", form()).andExpect(status().isCreated());
        var user = userRepository.findByUserName("nguyenan").orElseThrow();
        assertThat(user.getEmail()).isEqualTo("an@example.com");
        assertThat(user.getFullName()).isEqualTo("Nguyễn Văn An");
        assertThat(user.getPhone()).isEqualTo("0912345678");
        assertThat(user.getPassword()).startsWith("$2").doesNotContain("Matkhau");
    }

    @Test
    void dangKy_saiDuLieu_baoLoiTungTruong() throws Exception {
        var weak = form();
        weak.put("password", "123456");
        weak.put("confirmPassword", "123456");
        call("register", weak).andExpect(status().isBadRequest()).andExpect(jsonPath("$.password").exists());

        var phone = form();
        phone.put("phone", "0123");
        call("register", phone).andExpect(status().isBadRequest()).andExpect(jsonPath("$.phone").exists());

        var mismatch = form();
        mismatch.put("confirmPassword", "Khac@1234");
        call("register", mismatch).andExpect(status().isBadRequest()).andExpect(jsonPath("$.confirmPassword").exists());

        var young = form();
        young.put("birthDate", LocalDate.now().minusYears(10).toString());
        call("register", young).andExpect(status().isBadRequest()).andExpect(jsonPath("$.birthDate").exists());

        var terms = form();
        terms.put("acceptTerms", false);
        call("register", terms).andExpect(status().isBadRequest()).andExpect(jsonPath("$.acceptTerms").exists());
        assertThat(userRepository.count()).isZero();
    }

    @Test
    void dangKy_trungSoDienThoaiHoacEmail_bi409() throws Exception {
        call("register", form()).andExpect(status().isCreated());
        var samePhone = form();
        samePhone.put("userName", "khac01");
        samePhone.put("email", "khac@example.com");
        samePhone.put("phone", "+84912345678");
        call("register", samePhone).andExpect(status().isConflict()).andExpect(jsonPath("$.phone").exists());

        var sameEmail = form();
        sameEmail.put("userName", "khac02");
        sameEmail.put("phone", "0987654321");
        sameEmail.put("email", "an@example.COM");
        call("register", sameEmail).andExpect(status().isConflict()).andExpect(jsonPath("$.email").exists());
    }

    @Test
    void dangNhapSai5Lan_khoaTam_429() throws Exception {
        call("register", form()).andExpect(status().isCreated());
        for (int i = 0; i < 4; i++) {
            call("login", Map.of("userName", "nguyenan", "password", "Sai@12345")).andExpect(status().isUnauthorized());
        }
        call("login", Map.of("userName", "nguyenan", "password", "Sai@12345"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        call("login", Map.of("userName", "nguyenan", "password", "Matkhau@123")).andExpect(status().isTooManyRequests());
    }

    @Test
    void dangNhap_bangEmail_duoc() throws Exception {
        call("register", form()).andExpect(status().isCreated());
        call("login", Map.of("userName", "an@example.com", "password", "Matkhau@123"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").exists());
    }

    @Test
    void quenMatKhau_linkDungMotLan_tokenLuuDangHash() throws Exception {
        call("register", form()).andExpect(status().isCreated());
        call("forgot-password", Map.of("email", "khongco@example.com")).andExpect(status().isOk());
        call("forgot-password", Map.of("email", "an@example.com")).andExpect(status().isOk());

        var mails = mailService.sent().stream().filter(m -> m.subject().equals("CineTicket - Đặt lại mật khẩu")).toList();
        assertThat(mails).singleElement().satisfies(m -> assertThat(m.to()).isEqualTo("an@example.com"));
        String token = mails.get(0).text().replaceAll("(?s).*token=([A-Za-z0-9_-]+).*", "$1");
        assertThat(resetTokenRepository.findAll()).singleElement()
                .satisfies(t -> assertThat(t.getToken()).isNotEqualTo(token).hasSize(64));

        call("reset-password", Map.of("token", token, "newPassword", "Moi@12345", "confirmPassword", "Moi@12345"))
                .andExpect(status().isOk());
        call("reset-password", Map.of("token", token, "newPassword", "Moi@12345", "confirmPassword", "Moi@12345"))
                .andExpect(status().isBadRequest());
        call("login", Map.of("userName", "nguyenan", "password", "Moi@12345")).andExpect(status().isOk());
    }

    @Test
    void quenMatKhau_guiQua3Lan_khongTaoThemToken() throws Exception {
        call("register", form()).andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) {
            call("forgot-password", Map.of("email", "an@example.com")).andExpect(status().isOk());
        }
        assertThat(resetTokenRepository.count()).isEqualTo(3);
        assertThat(mailService.sent().stream().filter(m -> m.subject().contains("Đặt lại")).count()).isEqualTo(3);
    }
}
