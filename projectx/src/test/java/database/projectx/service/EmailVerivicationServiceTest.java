package database.projectx.service;

import database.projectx.exception.BadRequestException;
import database.projectx.exception.ResourceNotFoundException;
import database.projectx.model.User;
import database.projectx.model.UserEmails;
import database.projectx.model.VerificationToken;
import database.projectx.repository.UserEmailsRepository;
import database.projectx.repository.VerificationTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailVerivicationServiceTest {

    private static final String FRONTEND_URL = "http://localhost:5173";

    @Mock private VerificationTokenRepository tokenRepository;
    @Mock private UserEmailsRepository userEmailsRepository;
    @Mock private EmailService emailService;

    @InjectMocks private EmailVerivicationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "frontendUrl", FRONTEND_URL);
    }

    // ---------------- createVerificationToken ----------------

    @Test
    void createVerificationToken_shouldSaveHashedTokenWith24hTtl() {
        UserEmails userEmails = userEmails("alice@test.com", false);
        LocalDateTime before = LocalDateTime.now();

        String rawToken = service.createVerificationToken(userEmails);

        ArgumentCaptor<VerificationToken> captor = ArgumentCaptor.forClass(VerificationToken.class);
        verify(tokenRepository).save(captor.capture());
        VerificationToken saved = captor.getValue();

        assertThat(rawToken).isNotBlank();
        assertThat(saved.getUserEmail()).isSameAs(userEmails);
        assertThat(saved.getTokenHash()).hasSize(64).isEqualTo(sha256Hex(rawToken));
        assertThat(saved.getTokenHash()).isNotEqualTo(rawToken);
        assertThat(saved.getUsedAt()).isNull();
        assertThat(saved.getExpiresAt())
                .isAfter(before.plusHours(23))
                .isBefore(LocalDateTime.now().plusHours(25));
    }

    // ---------------- verifyEmail ----------------

    @Test
    void verifyEmail_whenTokenValid_shouldMarkUsedAndVerifyEmail() {
        UserEmails userEmails = userEmails("alice@test.com", false);
        VerificationToken token = token(userEmails, LocalDateTime.now().plusHours(1));
        when(tokenRepository.findByTokenHash(sha256Hex("raw-token"))).thenReturn(Optional.of(token));
        when(tokenRepository.markUsed(eq(sha256Hex("raw-token")), any(LocalDateTime.class))).thenReturn(1);

        service.verifyEmail("raw-token");

        assertThat(userEmails.getIsVerified()).isTrue();
        verify(tokenRepository).markUsed(eq(sha256Hex("raw-token")), any(LocalDateTime.class));
        verify(userEmailsRepository).save(userEmails);
    }

    @Test
    void verifyEmail_whenTokenNotFound_shouldThrowBadRequest() {
        when(tokenRepository.findByTokenHash(sha256Hex("raw-token"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.verifyEmail("raw-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Недействительная ссылка");

        verify(tokenRepository, never()).markUsed(anyString(), any());
        verify(userEmailsRepository, never()).save(any());
    }

    @Test
    void verifyEmail_whenTokenAlreadyUsed_shouldThrowBadRequest() {
        UserEmails userEmails = userEmails("alice@test.com", true);
        VerificationToken token = token(userEmails, LocalDateTime.now().plusHours(1));
        token.setUsedAt(LocalDateTime.now().minusMinutes(1));
        when(tokenRepository.findByTokenHash(sha256Hex("raw-token"))).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.verifyEmail("raw-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Email уже был подтвержден");

        verify(tokenRepository, never()).markUsed(anyString(), any());
        verify(userEmailsRepository, never()).save(any());
    }

    @Test
    void verifyEmail_whenTokenExpired_shouldThrowBadRequest() {
        UserEmails userEmails = userEmails("alice@test.com", false);
        VerificationToken token = token(userEmails, LocalDateTime.now().minusMinutes(1));
        when(tokenRepository.findByTokenHash(sha256Hex("raw-token"))).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.verifyEmail("raw-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Срок действия ссылки истек");

        verify(tokenRepository, never()).markUsed(anyString(), any());
        verify(userEmailsRepository, never()).save(any());
    }

    @Test
    void verifyEmail_whenRaceLost_shouldThrowBadRequestAndNotVerify() {
        UserEmails userEmails = userEmails("alice@test.com", false);
        VerificationToken token = token(userEmails, LocalDateTime.now().plusHours(1));
        when(tokenRepository.findByTokenHash(sha256Hex("raw-token"))).thenReturn(Optional.of(token));
        when(tokenRepository.markUsed(eq(sha256Hex("raw-token")), any(LocalDateTime.class))).thenReturn(0);

        assertThatThrownBy(() -> service.verifyEmail("raw-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Ссылка была уже использована");

        assertThat(userEmails.getIsVerified()).isFalse();
        verify(userEmailsRepository, never()).save(any());
    }

    // ---------------- sendVerificationEmail ----------------

    @Test
    void sendVerificationEmail_whenNoEmailAttached_shouldThrowNotFound() {
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendVerificationEmail(1L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Email не привязан к аккаунту");

        verify(tokenRepository, never()).deleteByUserEmail(any());
        verify(emailService, never()).sendVerificationEmail(anyString(), anyString());
    }

    @Test
    void sendVerificationEmail_whenEmailAlreadyVerified_shouldThrowBadRequest() {
        UserEmails userEmails = userEmails("alice@test.com", true);
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.of(userEmails));

        assertThatThrownBy(() -> service.sendVerificationEmail(1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Email уже подтвержден");

        verify(tokenRepository, never()).deleteByUserEmail(any());
        verify(tokenRepository, never()).save(any());
        verify(emailService, never()).sendVerificationEmail(anyString(), anyString());
    }

    @Test
    void sendVerificationEmail_shouldDeleteOldTokensCreateNewAndSendLink() {
        UserEmails userEmails = userEmails("alice@test.com", false);
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.of(userEmails));

        service.sendVerificationEmail(1L);

        verify(tokenRepository).deleteByUserEmail(userEmails);

        ArgumentCaptor<VerificationToken> tokenCaptor = ArgumentCaptor.forClass(VerificationToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        VerificationToken saved = tokenCaptor.getValue();
        assertThat(saved.getUserEmail()).isSameAs(userEmails);

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(eq("alice@test.com"), linkCaptor.capture());
        String link = linkCaptor.getValue();
        String prefix = FRONTEND_URL + "/verify-email?token=";
        assertThat(link).startsWith(prefix);

        String rawToken = link.substring(prefix.length());
        assertThat(rawToken).isNotBlank();
        assertThat(saved.getTokenHash()).isEqualTo(sha256Hex(rawToken));

        var order = inOrder(tokenRepository, emailService);
        order.verify(tokenRepository).deleteByUserEmail(userEmails);
        order.verify(tokenRepository).save(any(VerificationToken.class));
        order.verify(emailService).sendVerificationEmail(eq("alice@test.com"), anyString());
    }

    private static UserEmails userEmails(String email, boolean verified) {
        User user = new User();
        user.setId(1L);
        user.setDisplayName("alice");

        UserEmails userEmails = new UserEmails();
        userEmails.setUser(user);
        userEmails.setEmail(email);
        userEmails.setIsVerified(verified);
        return userEmails;
    }

    private static VerificationToken token(UserEmails userEmails, LocalDateTime expiresAt) {
        VerificationToken token = new VerificationToken();
        token.setUserEmail(userEmails);
        token.setExpiresAt(expiresAt);
        return token;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
