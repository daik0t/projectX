package database.projectx.service;

import database.projectx.exception.BadRequestException;
import database.projectx.exception.ResourceNotFoundException;
import database.projectx.model.User;
import database.projectx.model.UserEmails;
import database.projectx.repository.UserEmailsRepository;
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
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    private static final String PREFIX = "email_verify";
    private static final String FRONTEND_URL = "http://localhost:5173";

    @Mock private TokenStorageService tokenStorageService;
    @Mock private UserEmailsRepository userEmailsRepository;
    @Mock private EmailService emailService;

    @InjectMocks private EmailVerificationService emailVerificationService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailVerificationService, "frontendUrl", FRONTEND_URL);
    }

    // ---------------- createVerificationToken ----------------

    @Test
    void createVerificationToken_shouldSaveHashedTokenWith24hTtl() {
        UserEmails userEmails = userEmails(10L, "alice@test.com", false);

        String rawToken = emailVerificationService.createVerificationToken(userEmails);

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(tokenStorageService).saveForOwner(
                eq(PREFIX), hashCaptor.capture(), eq("10"), eq(Duration.ofHours(24)));

        assertThat(rawToken).isNotBlank();
        assertThat(hashCaptor.getValue()).hasSize(64).matches("[0-9a-f]+")
                .isEqualTo(sha256Hex(rawToken))
                .isNotEqualTo(rawToken);
    }

    // ---------------- verifyEmail ----------------

    @Test
    void verifyEmail_whenTokenValid_shouldMarkEmailVerified() {
        UserEmails userEmails = userEmails(10L, "alice@test.com", false);
        when(tokenStorageService.consume(PREFIX, sha256Hex("raw-token"))).thenReturn("10");
        when(userEmailsRepository.findById(10L)).thenReturn(Optional.of(userEmails));

        emailVerificationService.verifyEmail("raw-token");

        assertThat(userEmails.getIsVerified()).isTrue();
        verify(userEmailsRepository).save(userEmails);
    }

    @Test
    void verifyEmail_whenTokenNotFound_shouldThrowBadRequest() {
        when(tokenStorageService.consume(PREFIX, sha256Hex("raw-token"))).thenReturn(null);

        assertThatThrownBy(() -> emailVerificationService.verifyEmail("raw-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Недействительная или просроченная ссылка");

        verify(userEmailsRepository, never()).findById(org.mockito.ArgumentMatchers.anyLong());
        verify(userEmailsRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void verifyEmail_whenEmailNotFound_shouldThrowBadRequest() {
        when(tokenStorageService.consume(PREFIX, sha256Hex("raw-token"))).thenReturn("10");
        when(userEmailsRepository.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emailVerificationService.verifyEmail("raw-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Email не найден");

        verify(userEmailsRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void verifyEmail_whenEmailAlreadyVerified_shouldThrowBadRequest() {
        UserEmails userEmails = userEmails(10L, "alice@test.com", true);
        when(tokenStorageService.consume(PREFIX, sha256Hex("raw-token"))).thenReturn("10");
        when(userEmailsRepository.findById(10L)).thenReturn(Optional.of(userEmails));

        assertThatThrownBy(() -> emailVerificationService.verifyEmail("raw-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Email уже подтвержден");

        verify(userEmailsRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    // ---------------- sendVerificationEmail ----------------

    @Test
    void sendVerificationEmail_whenNoEmailAttached_shouldThrowNotFound() {
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emailVerificationService.sendVerificationEmail(1L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Email не привязан к аккаунту");

        verify(tokenStorageService, never()).saveForOwner(anyString(), anyString(), anyString(), org.mockito.ArgumentMatchers.any());
        verify(emailService, never()).sendVerificationEmail(anyString(), anyString());
    }

    @Test
    void sendVerificationEmail_whenEmailAlreadyVerified_shouldThrowBadRequest() {
        UserEmails userEmails = userEmails(10L, "alice@test.com", true);
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.of(userEmails));

        assertThatThrownBy(() -> emailVerificationService.sendVerificationEmail(1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Email уже подтвержден");

        verify(tokenStorageService, never()).saveForOwner(anyString(), anyString(), anyString(), org.mockito.ArgumentMatchers.any());
        verify(emailService, never()).sendVerificationEmail(anyString(), anyString());
    }

    @Test
    void sendVerificationEmail_shouldCreateTokenAndSendLink() {
        UserEmails userEmails = userEmails(10L, "alice@test.com", false);
        when(userEmailsRepository.findByUserId(1L)).thenReturn(Optional.of(userEmails));

        emailVerificationService.sendVerificationEmail(1L);

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(tokenStorageService).saveForOwner(
                eq(PREFIX), hashCaptor.capture(), eq("10"), eq(Duration.ofHours(24)));

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(eq("alice@test.com"), linkCaptor.capture());

        String prefix = FRONTEND_URL + "/verify-email?token=";
        assertThat(linkCaptor.getValue()).startsWith(prefix);
        String rawToken = linkCaptor.getValue().substring(prefix.length());
        assertThat(rawToken).isNotBlank();
        assertThat(hashCaptor.getValue()).isEqualTo(sha256Hex(rawToken));
    }

    private static UserEmails userEmails(Long id, String email, boolean verified) {
        User user = new User();
        user.setId(1L);
        user.setDisplayName("alice");

        UserEmails userEmails = new UserEmails();
        userEmails.setId(id);
        userEmails.setUser(user);
        userEmails.setEmail(email);
        userEmails.setIsVerified(verified);
        return userEmails;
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
