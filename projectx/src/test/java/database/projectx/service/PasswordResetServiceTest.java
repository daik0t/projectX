package database.projectx.service;

import database.projectx.exception.BadRequestException;
import database.projectx.model.User;
import database.projectx.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock private TokenStorageService tokenStorageService;
    @Mock private UserRepository userRepository;
    @InjectMocks private PasswordResetService passwordResetService;

    @Test
    void createResetToken_shouldSaveHashedTokenWithTtl() {
        User user = new User();
        user.setId(1L);

        String rawToken = passwordResetService.createResetToken(user);

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(tokenStorageService).saveForOwner(
                eq("pwd_reset"), hashCaptor.capture(), eq("1"), eq(Duration.ofMinutes(15)));

        assertThat(rawToken).isNotBlank();
        // В Redis хранится SHA-256 (64 hex-символа), а не сам токен
        assertThat(hashCaptor.getValue()).hasSize(64).matches("[0-9a-f]+")
                .isEqualTo(sha256Hex(rawToken))
                .isNotEqualTo(rawToken);
    }

    @Test
    void validAndConsumeToken_whenFound_shouldReturnUser() {
        User user = new User();
        user.setId(1L);

        when(tokenStorageService.consume("pwd_reset", sha256Hex("rawToken"))).thenReturn("1");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        User result = passwordResetService.validAndConsumeToken("rawToken");

        assertThat(result).isSameAs(user);
        verify(tokenStorageService).consume("pwd_reset", sha256Hex("rawToken"));
        verify(userRepository).findById(1L);
    }

    @Test
    void validAndConsumeToken_whenTokenNotFound_shouldThrowBadRequest() {
        when(tokenStorageService.consume("pwd_reset", sha256Hex("rawToken"))).thenReturn(null);

        assertThatThrownBy(() -> passwordResetService.validAndConsumeToken("rawToken"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Недействительная или просроченная ссылка");

        verify(userRepository, never()).findById(anyLong());
    }

    @Test
    void validAndConsumeToken_whenUserNotFound_shouldThrowBadRequest() {
        when(tokenStorageService.consume("pwd_reset", sha256Hex("rawToken"))).thenReturn("1");
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> passwordResetService.validAndConsumeToken("rawToken"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Пользователь не найден");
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
