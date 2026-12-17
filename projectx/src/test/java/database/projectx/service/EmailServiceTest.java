package database.projectx.service;

import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    private static final String FROM = "noreply@projectx.com";

    @Mock private JavaMailSender mailSender;

    private EmailService emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailService(mailSender);
        emailService.fromAddress = FROM;
    }

    // ---------------- sendPasswordResetEmail ----------------

    @Test
    void sendPasswordResetEmail_shouldSendHtmlEmailWithLink() throws Exception {
        MimeMessage message = newMimeMessage();
        when(mailSender.createMimeMessage()).thenReturn(message);

        emailService.sendPasswordResetEmail("alice@test.com", "http://localhost:5173/reset-password?token=abc");

        verify(mailSender).send(message);
        assertThat(message.getSubject()).isEqualTo("Сброс пароля в ProjectX");
        assertThat(message.getFrom()[0].toString()).isEqualTo(FROM);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("alice@test.com");
        assertThat(contentOf(message)).contains("http://localhost:5173/reset-password?token=abc");
    }

    @Test
    void sendPasswordResetEmail_whenMessagingFails_shouldThrowRuntimeException() {
        MimeMessage message = newMimeMessage();
        when(mailSender.createMimeMessage()).thenReturn(message);
        // Некорректный адрес отправителя провоцирует MessagingException при setFrom.
        emailService.fromAddress = "invalid@@address";

        assertThatThrownBy(() -> emailService.sendPasswordResetEmail(
                "alice@test.com", "http://localhost:5173/reset-password?token=abc"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Не удалось отправить письмо");

        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    // ---------------- sendVerificationEmail ----------------

    @Test
    void sendVerificationEmail_shouldSendEmailWithLink() throws Exception {
        MimeMessage message = newMimeMessage();
        when(mailSender.createMimeMessage()).thenReturn(message);

        emailService.sendVerificationEmail("alice@test.com", "http://localhost:5173/verify-email?token=xyz");

        verify(mailSender).send(message);
        assertThat(message.getSubject()).isEqualTo("Подтверждение почты в ProjectX");
        assertThat(message.getFrom()[0].toString()).isEqualTo(FROM);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("alice@test.com");
        assertThat(contentOf(message)).contains("http://localhost:5173/verify-email?token=xyz");
    }

    @Test
    void sendVerificationEmail_whenMessagingFails_shouldNotThrowAndNotSend() {
        MimeMessage message = newMimeMessage();
        when(mailSender.createMimeMessage()).thenReturn(message);
        emailService.fromAddress = "invalid@@address";

        emailService.sendVerificationEmail("alice@test.com", "http://localhost:5173/verify-email?token=xyz");

        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    private static MimeMessage newMimeMessage() {
        return new MimeMessage(Session.getInstance(new Properties()));
    }

    private static String contentOf(MimeMessage message) throws Exception {
        return contentOf(message.getContent());
    }

    private static String contentOf(Object content) throws Exception {
        if (content instanceof Multipart multipart) {
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                builder.append(contentOf(multipart.getBodyPart(i).getContent()));
            }
            return builder.toString();
        }
        return String.valueOf(content);
    }
}
