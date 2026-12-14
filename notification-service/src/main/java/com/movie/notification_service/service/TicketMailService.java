package com.movie.notification_service.service;

import com.movie.notification_service.client.UserClient;
import com.movie.notification_service.messaging.BookingEvent;
import com.movie.notification_service.messaging.PaymentEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketMailService {

    private static final DateTimeFormatter SHOWTIME = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy");

    private final JavaMailSender mailSender;
    private final UserClient userClient;
    private final QrCodeService qrCodeService;
    private final SentRegistry sentRegistry;

    @Value("${app.mail.from}")
    private String from;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public void sendTicket(BookingEvent e) {
        String key = "ticket:" + e.bookingId();
        if (sentRegistry.alreadySent(key)) {
            log.info("Bỏ qua email vé đã gửi bookingId={}", e.bookingId());
            return;
        }
        UserClient.UserInfo user = userClient.find(e.userId());
        String qrContent = e.ticketCode() + "|" + e.bookingId();
        byte[] qr = qrCodeService.png(qrContent, 320);
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:560px;margin:auto;background:#0f1035;color:#fff;border-radius:14px;overflow:hidden">
                  <div style="background:linear-gradient(90deg,#663399,#3b1d8f);padding:20px 24px">
                    <div style="font-size:22px;font-weight:bold;letter-spacing:1px">CINETICKET</div>
                    <div style="opacity:.85">Vé điện tử của bạn</div>
                  </div>
                  <div style="padding:24px">
                    <p>Xin chào <b>%s</b>, cảm ơn bạn đã đặt vé. Đưa mã QR bên dưới cho nhân viên soát vé khi vào rạp.</p>
                    <h2 style="color:#f3ea28;margin:16px 0 8px;text-transform:uppercase">%s</h2>
                    <table style="width:100%%;color:#fff;border-collapse:collapse">
                      <tr><td style="padding:4px 0;opacity:.7">Rạp</td><td style="text-align:right">%s</td></tr>
                      <tr><td style="padding:4px 0;opacity:.7">Phòng</td><td style="text-align:right">%s</td></tr>
                      <tr><td style="padding:4px 0;opacity:.7">Suất chiếu</td><td style="text-align:right"><b>%s</b></td></tr>
                      <tr><td style="padding:4px 0;opacity:.7">Ghế</td><td style="text-align:right">%s</td></tr>
                      <tr><td style="padding:4px 0;opacity:.7">Tổng tiền</td><td style="text-align:right"><b>%s</b></td></tr>
                      <tr><td style="padding:4px 0;opacity:.7">Mã giao dịch</td><td style="text-align:right">%s</td></tr>
                    </table>
                    <div style="text-align:center;margin:22px 0 8px">
                      <img src="cid:ticket-qr" width="220" height="220" alt="Mã QR vé" style="background:#fff;padding:10px;border-radius:10px"/>
                      <div style="margin-top:10px;font-size:18px;letter-spacing:2px;font-weight:bold">%s</div>
                    </div>
                    <p style="text-align:center"><a href="%s/tickets" style="display:inline-block;background:#f3ea28;color:#111;padding:10px 18px;border-radius:8px;text-decoration:none;font-weight:bold">Xem vé của tôi</a></p>
                    <p style="font-size:12px;opacity:.7">Bạn có thể hủy vé và nhận hoàn tiền trước giờ chiếu ít nhất 30 phút tại trang Vé của tôi.</p>
                  </div>
                </div>
                """.formatted(esc(user.userName()), esc(e.movieTitle()), esc(e.cinemaName()), esc(e.roomName()),
                esc(showtime(e.startTime())), esc(String.join(", ", e.seats() == null ? java.util.List.of() : e.seats())),
                esc(money(e.totalPrice())), esc(e.paymentRef()), esc(e.ticketCode()), frontendUrl);
        send(user.email(), "[CineTicket] Vé xem phim " + e.movieTitle() + " - " + showtime(e.startTime()), html, qr);
        sentRegistry.markSent(key);
        log.info("MAIL_SENT kind=ticket bookingId={} to={}", e.bookingId(), mask(user.email()));
    }

    public void sendRefund(PaymentEvent e) {
        String key = "refund:" + e.txnRef();
        if (sentRegistry.alreadySent(key)) return;
        UserClient.UserInfo user = userClient.find(e.userId());
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:560px;margin:auto;background:#0f1035;color:#fff;border-radius:14px;overflow:hidden">
                  <div style="background:linear-gradient(90deg,#663399,#3b1d8f);padding:20px 24px">
                    <div style="font-size:22px;font-weight:bold;letter-spacing:1px">CINETICKET</div>
                    <div style="opacity:.85">Thông báo hoàn tiền</div>
                  </div>
                  <div style="padding:24px">
                    <p>Xin chào <b>%s</b>,</p>
                    <p>CineTicket đã gửi yêu cầu hoàn <b style="color:#f3ea28">%s</b> cho đơn <b>%s</b> về tài khoản bạn đã dùng để thanh toán.</p>
                    <p>Lý do: %s</p>
                    <p style="font-size:12px;opacity:.7">Tiền thường về tài khoản trong 1 đến 7 ngày làm việc tùy ngân hàng. Mã giao dịch gốc: %s.</p>
                    <p style="text-align:center"><a href="%s/tickets" style="display:inline-block;background:#f3ea28;color:#111;padding:10px 18px;border-radius:8px;text-decoration:none;font-weight:bold">Xem vé của tôi</a></p>
                  </div>
                </div>
                """.formatted(esc(user.userName()), esc(money(e.amount())), esc(shortId(e.bookingId())),
                esc(e.reason() == null ? "Đơn không thể xuất vé" : e.reason()), esc(e.txnRef()), frontendUrl);
        send(user.email(), "[CineTicket] Đã hoàn tiền đơn " + shortId(e.bookingId()), html, null);
        sentRegistry.markSent(key);
        log.info("MAIL_SENT kind=refund bookingId={} txnRef={} to={}", e.bookingId(), e.txnRef(), mask(user.email()));
    }

    private void send(String to, String subject, String html, byte[] qr) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            if (qr != null) helper.addInline("ticket-qr", new ByteArrayResource(qr), "image/png");
            mailSender.send(message);
        } catch (MessagingException e) {
            throw new IllegalStateException("Không tạo được email: " + e.getMessage(), e);
        }
    }

    private static String showtime(String iso) {
        if (iso == null) return "";
        try {
            return LocalDateTime.parse(iso).format(SHOWTIME);
        } catch (RuntimeException e) {
            return iso;
        }
    }

    private static String money(Long amount) {
        return amount == null ? "" : NumberFormat.getInstance(new Locale("vi", "VN")).format(amount) + " đ";
    }

    private static String shortId(String id) {
        return id == null ? "" : id.substring(0, Math.min(8, id.length())).toUpperCase();
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s, StandardCharsets.UTF_8.name());
    }

    private static String mask(String email) {
        int at = email.indexOf('@');
        return at <= 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }
}
