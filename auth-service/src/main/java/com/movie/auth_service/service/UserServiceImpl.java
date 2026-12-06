package com.movie.auth_service.service;

import com.movie.auth_service.dto.request.ChangePasswordRequestDTO;
import com.movie.auth_service.dto.request.ForgotPasswordRequestDTO;
import com.movie.auth_service.dto.request.LoginRequestDTO;
import com.movie.auth_service.dto.request.RegisterRequestDTO;
import com.movie.auth_service.dto.request.ResetPasswordRequestDTO;
import com.movie.auth_service.dto.request.TokenRefreshRequestDTO;
import com.movie.auth_service.dto.response.JwtResponseDTO;
import com.movie.auth_service.dto.response.UserInternalResponseDTO;
import com.movie.auth_service.dto.response.UserResponseDTO;
import com.movie.auth_service.entity.EmailVerificationToken;
import com.movie.auth_service.entity.PasswordResetToken;
import com.movie.auth_service.entity.RefreshToken;
import com.movie.auth_service.entity.User;
import com.movie.auth_service.jwt.JwtUtils;
import com.movie.auth_service.repository.EmailVerificationTokenRepository;
import com.movie.auth_service.repository.PasswordResetTokenRepository;
import com.movie.auth_service.repository.RefreshTokenRepository;
import com.movie.auth_service.repository.UserRepository;
import com.movie.auth_service.security.CustomUserDetails;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.transaction.annotation.Transactional;
import com.movie.auth_service.exception.ApiException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.Period;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class UserServiceImpl implements UserService{
    @Autowired
    UserRepository userRepository;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Autowired
    PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtUtils jwtUtils;

    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    ModelMapper modelMapper;

    @Autowired
    MailService mailService;

    private static final int MIN_AGE = 13;
    private static final int MAX_FAILED_LOGINS = 5;
    private static final int LOCK_MINUTES = 15;
    private static final int MAX_RESET_REQUESTS = 3;
    private static final int RESET_WINDOW_MINUTES = 15;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${app.password-reset-expiration-ms:900000}")
    private long passwordResetExpirationMs;

    @Value("${app.password-reset-url:http://localhost:5173/reset-password}")
    private String passwordResetUrl;

    @Value("${app.email-verification-expiration-ms:86400000}")
    private long emailVerificationExpirationMs;

    @Value("${app.email-verification-url:http://localhost:5173/verify-email}")
    private String emailVerificationUrl;

    @Override
    @Transactional
    public String registerUser(RegisterRequestDTO req) {
        String userName = req.getUserName().trim();
        String email = req.getEmail().trim().toLowerCase(Locale.ROOT);
        String phone = normalizePhone(req.getPhone());

        if (!req.getPassword().equals(req.getConfirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mật khẩu nhập lại không khớp",
                    Map.of("confirmPassword", "Mật khẩu nhập lại không khớp"), null);
        }
        if (Period.between(req.getBirthDate(), LocalDate.now()).getYears() < MIN_AGE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Bạn cần đủ " + MIN_AGE + " tuổi để đăng ký",
                    Map.of("birthDate", "Bạn cần đủ " + MIN_AGE + " tuổi để đăng ký"), null);
        }
        if (req.getBirthDate().isBefore(LocalDate.now().minusYears(120))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngày sinh không hợp lệ",
                    Map.of("birthDate", "Ngày sinh không hợp lệ"), null);
        }
        if (req.getPassword().toLowerCase(Locale.ROOT).contains(userName.toLowerCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mật khẩu không được chứa tên đăng nhập",
                    Map.of("password", "Mật khẩu không được chứa tên đăng nhập"), null);
        }
        if (userRepository.existsByUserNameIgnoreCase(userName)) {
            throw ApiException.field("userName", "Tên đăng nhập đã có người dùng");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.field("email", "Email này đã được đăng ký");
        }
        if (userRepository.existsByPhone(phone)) {
            throw ApiException.field("phone", "Số điện thoại này đã được đăng ký");
        }

        User user = new User();
        user.setUserName(userName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setFullName(req.getFullName().trim().replaceAll("\\s+", " "));
        user.setBirthDate(req.getBirthDate());
        String cinema = req.getFavoriteCinemaId();
        user.setFavoriteCinemaId(cinema == null || cinema.isBlank() ? null : cinema.trim());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setRole("USER");
        user.setEmailVerified(false);
        userRepository.save(user);

        EmailVerificationToken verificationToken = new EmailVerificationToken();
        verificationToken.setUserId(user.getId());
        verificationToken.setToken(UUID.randomUUID().toString());
        verificationToken.setExpiresAt(LocalDateTime.now().plus(java.time.Duration.ofMillis(emailVerificationExpirationMs)));
        emailVerificationTokenRepository.save(verificationToken);

        mailService.send(user.getEmail(), "CineTicket - Xác minh email",
                "Chào " + user.getFullName() + ",\n\nCảm ơn bạn đã đăng ký CineTicket. Bấm link sau để xác minh email:\n"
                        + emailVerificationUrl + "?token=" + verificationToken.getToken()
                        + "\n\nNếu bạn không đăng ký, hãy bỏ qua email này.");

        return "Đăng ký thành công! Bạn có thể đăng nhập ngay.";
    }

    static String normalizePhone(String raw) {
        String p = raw.trim().replaceAll("[\\s.-]", "");
        return p.startsWith("+84") ? "0" + p.substring(3) : p;
    }

    @Override
    public JwtResponseDTO authenticateUser(LoginRequestDTO loginRequest) {
        String login = loginRequest.getUserName().trim();
        User account = userRepository.findByUserName(login)
                .or(() -> userRepository.findByEmailIgnoreCase(login))
                .orElse(null);
        LocalDateTime now = LocalDateTime.now();
        if (account != null && account.getLockedUntil() != null && account.getLockedUntil().isAfter(now)) {
            throw lockedError(account.getLockedUntil(), now);
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(login, loginRequest.getPassword()));
        } catch (BadCredentialsException ex) {
            if (account != null) {
                int failed = account.getFailedLoginCount() + 1;
                if (failed >= MAX_FAILED_LOGINS) {
                    account.setFailedLoginCount(0);
                    account.setLockedUntil(now.plusMinutes(LOCK_MINUTES));
                    userRepository.save(account);
                    log.warn("Khóa tạm tài khoản {} sau {} lần đăng nhập sai", account.getUserName(), MAX_FAILED_LOGINS);
                    throw lockedError(account.getLockedUntil(), now);
                }
                account.setFailedLoginCount(failed);
                userRepository.save(account);
            }
            throw ex;
        }
        if (account != null && (account.getFailedLoginCount() > 0 || account.getLockedUntil() != null)) {
            account.setFailedLoginCount(0);
            account.setLockedUntil(null);
            userRepository.save(account);
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

        String roleClean = userDetails.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        String accessToken = jwtUtils.generateJwt(userDetails.getUsername(), userDetails.getId(), roleClean);
        String refreshToken = jwtUtils.generateRefreshJwt(userDetails.getUsername(), userDetails.getId(), roleClean);

        RefreshToken refreshTokenEntity = new RefreshToken();
        refreshTokenEntity.setUserId(userDetails.getId());
        refreshTokenEntity.setToken(refreshToken);
        refreshTokenEntity.setRevoked(false);
        refreshTokenEntity.setExpiresAt(toLocalDateTime(jwtUtils.getExpirationDateFromJwt(refreshToken)));
        refreshTokenRepository.save(refreshTokenEntity);

        return new JwtResponseDTO(accessToken, refreshToken, userDetails.getId(), userDetails.getUsername(), roleClean);
    }

    @Override
    public JwtResponseDTO refreshAccessToken(TokenRefreshRequestDTO refreshRequest) {
        String refreshToken = refreshRequest.getRefreshToken();

        if (refreshToken != null && jwtUtils.validateJwt(refreshToken)) {
            RefreshToken storedToken = refreshTokenRepository.findByToken(refreshToken)
                    .orElseThrow(() -> new RuntimeException("Refresh token không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại!"));

            if (storedToken.isRevoked()) {
                throw new RuntimeException("Refresh token đã bị thu hồi. Vui lòng đăng nhập lại!");
            }

            String username = jwtUtils.getUserNameFromJwt(refreshToken);
            String userId = jwtUtils.getUserIdFromJwt(refreshToken);
            String role = jwtUtils.getRoleFromJwt(refreshToken);

            String newAccessToken = jwtUtils.generateJwt(username, userId, role);

            return new JwtResponseDTO(newAccessToken, refreshToken, userId, username, role);
        }

        throw new RuntimeException("Refresh token không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại!");
    }

    @Override
    public void logout(TokenRefreshRequestDTO logoutRequest) {
        refreshTokenRepository.findByToken(logoutRequest.getRefreshToken())
                .ifPresent(storedToken -> {
                    storedToken.setRevoked(true);
                    refreshTokenRepository.save(storedToken);
                });
    }

    private LocalDateTime toLocalDateTime(java.util.Date date) {
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequestDTO forgotPasswordRequest) {
        String email = forgotPasswordRequest.getEmail().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            LocalDateTime now = LocalDateTime.now();
            if (passwordResetTokenRepository.countByUserIdAndCreatedAtAfter(user.getId(), now.minusMinutes(RESET_WINDOW_MINUTES)) >= MAX_RESET_REQUESTS) {
                log.warn("Yêu cầu đặt lại mật khẩu quá nhiều lần cho {}", MailService.mask(email));
                return;
            }
            var pending = passwordResetTokenRepository.findByUserIdAndUsedFalse(user.getId());
            pending.forEach(t -> t.setUsed(true));
            passwordResetTokenRepository.saveAll(pending);

            byte[] raw = new byte[32];
            RANDOM.nextBytes(raw);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);

            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUserId(user.getId());
            resetToken.setToken(sha256(token));
            resetToken.setUsed(false);
            resetToken.setExpiresAt(now.plus(java.time.Duration.ofMillis(passwordResetExpirationMs)));
            passwordResetTokenRepository.save(resetToken);

            long minutes = passwordResetExpirationMs / 60000;
            mailService.send(user.getEmail(), "CineTicket - Đặt lại mật khẩu",
                    "Chào " + (user.getFullName() == null ? user.getUserName() : user.getFullName()) + ",\n\n"
                            + "Có người vừa yêu cầu đặt lại mật khẩu cho tài khoản CineTicket của bạn. Bấm link sau để đặt mật khẩu mới (hiệu lực "
                            + minutes + " phút, chỉ dùng được một lần):\n" + passwordResetUrl + "?token=" + token
                            + "\n\nNếu không phải bạn, hãy bỏ qua email này, mật khẩu cũ vẫn giữ nguyên.");
        });
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequestDTO req) {
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mật khẩu nhập lại không khớp",
                    Map.of("confirmPassword", "Mật khẩu nhập lại không khớp"), null);
        }
        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(sha256(req.getToken().trim()))
                .filter(t -> !t.isUsed() && t.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Link đặt lại mật khẩu không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu lại."));

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Link đặt lại mật khẩu không hợp lệ"));

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        resetToken.setUsed(true);
        passwordResetTokenRepository.save(resetToken);

        var activeTokens = refreshTokenRepository.findByUserIdAndRevokedFalse(user.getId());
        activeTokens.forEach(rt -> rt.setRevoked(true));
        refreshTokenRepository.saveAll(activeTokens);
    }

    private ApiException lockedError(LocalDateTime until, LocalDateTime now) {
        long seconds = Math.max(1, java.time.Duration.between(now, until).getSeconds());
        long minutes = (seconds + 59) / 60;
        return ApiException.tooMany("Tài khoản tạm khóa do nhập sai mật khẩu nhiều lần. Thử lại sau " + minutes + " phút.", seconds);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void verifyEmail(String token) {
        EmailVerificationToken verificationToken = emailVerificationTokenRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Token xác minh email không hợp lệ!"));

        if (verificationToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            emailVerificationTokenRepository.delete(verificationToken);
            throw new RuntimeException("Token xác minh email đã hết hạn. Vui lòng yêu cầu gửi lại!");
        }

        User user = userRepository.findById(verificationToken.getUserId())
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy thông tin người dùng"));

        user.setEmailVerified(true);
        userRepository.save(user);

        emailVerificationTokenRepository.delete(verificationToken);
    }

    @Override
    public UserResponseDTO getMyProfile() {
        User user = getCurrentAuthenticatedUser();
        return modelMapper.map(user, UserResponseDTO.class);
    }

    @Override
    public void changePassword(ChangePasswordRequestDTO changePasswordRequest) {
        User user = getCurrentAuthenticatedUser();

        if (!passwordEncoder.matches(changePasswordRequest.getCurrentPassword(), user.getPassword())) {
            throw new RuntimeException("Mật khẩu hiện tại không chính xác!");
        }

        user.setPassword(passwordEncoder.encode(changePasswordRequest.getNewPassword()));
        userRepository.save(user);

        var activeTokens = refreshTokenRepository.findByUserIdAndRevokedFalse(user.getId());
        activeTokens.forEach(rt -> rt.setRevoked(true));
        refreshTokenRepository.saveAll(activeTokens);
    }

    private User getCurrentAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

        return userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy thông tin người dùng"));
    }

    @Override
    public UserInternalResponseDTO getInternalUserById(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));

        return UserInternalResponseDTO.builder()
                .id(user.getId())
                .userName(user.getUserName())
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }
}
