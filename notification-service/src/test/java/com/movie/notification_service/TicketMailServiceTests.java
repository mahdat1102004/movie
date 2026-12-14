package com.movie.notification_service;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.movie.notification_service.client.UserClient;
import com.movie.notification_service.messaging.BookingEvent;
import com.movie.notification_service.messaging.PaymentEvent;
import com.movie.notification_service.service.QrCodeService;
import com.movie.notification_service.service.SentRegistry;
import com.movie.notification_service.service.TicketMailService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class TicketMailServiceTests {

    JavaMailSender mailSender = mock(JavaMailSender.class);
    UserClient userClient = mock(UserClient.class);
    SentRegistry registry = mock(SentRegistry.class);
    QrCodeService qr = new QrCodeService();
    Set<String> sent = new HashSet<>();
    TicketMailService service;

    BookingEvent event = new BookingEvent("e1", "booking.confirmed", "11111111-2222-3333-4444-555555555555", "u1", "alice",
            "TXN1", "VNPAY-14123456", "CINETICKET-111111112222", "Phim <A>", "Rạp 1", "Phòng 1", "2026-12-07T19:30",
            List.of("A1 (Người lớn)", "A2 (HSSV)"), 150000L, "CONFIRMED", null, null);

    @BeforeEach
    void setUp() {
        service = new TicketMailService(mailSender, userClient, qr, registry);
        ReflectionTestUtils.setField(service, "from", "CineTicket <no-reply@cineticket.local>");
        ReflectionTestUtils.setField(service, "frontendUrl", "http://localhost:5173");
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
        when(userClient.find("u1")).thenReturn(new UserClient.UserInfo("u1", "alice", "alice@example.test", "USER"));
        when(registry.alreadySent(anyString())).thenAnswer(inv -> sent.contains(inv.getArgument(0, String.class)));
        doAnswer(inv -> sent.add(inv.getArgument(0))).when(registry).markSent(anyString());
    }

    @Test
    void maQrDocLaiDungNoiDung() throws Exception {
        byte[] png = qr.png("CINETICKET-ABC|booking-1", 240);
        var image = ImageIO.read(new ByteArrayInputStream(png));
        var bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
        assertThat(new QRCodeReader().decode(bitmap).getText()).isEqualTo("CINETICKET-ABC|booking-1");
    }

    @Test
    void guiEmailVeCoQr_vaKhongGuiLaiLanHai() throws Exception {
        service.sendTicket(event);
        service.sendTicket(event);

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        MimeMessage message = captor.getValue();
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("alice@example.test");
        assertThat(message.getSubject()).contains("Phim <A>").contains("19:30");
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        message.writeTo(raw);
        String body = raw.toString();
        assertThat(body).contains("cid:ticket-qr").contains("Content-ID: <ticket-qr>").contains("image/png")
                .contains("Phim &lt;A&gt;").doesNotContain("Phim <A>");
    }

    @Test
    void loiMayChuMail_thiNemLoiDeRabbitThuLai() {
        doThrow(new org.springframework.mail.MailSendException("Mail server không phản hồi")).when(mailSender).send(any(MimeMessage.class));
        assertThatThrownBy(() -> service.sendTicket(event)).isInstanceOf(org.springframework.mail.MailSendException.class);
        assertThat(sent).isEmpty();
    }

    @Test
    void guiEmailHoanTien() {
        service.sendRefund(new PaymentEvent("r1", "payment.refunded", "p1", "TXN1", event.bookingId(), "u1", 150000L,
                null, null, "AUTO", "Khách hủy vé", null));
        verify(mailSender).send(any(MimeMessage.class));
        assertThat(sent).containsExactly("refund:TXN1");
    }
}
