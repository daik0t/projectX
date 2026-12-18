package database.projectx.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import database.projectx.dto.VerifyEmailRequest;
import database.projectx.exception.BadRequestException;
import database.projectx.exception.ResourceNotFoundException;
import database.projectx.model.User;
import database.projectx.security.CustomUserDetails;
import database.projectx.service.EmailVerificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class VerificationEmailControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private EmailVerificationService emailVerificationService;

    private CustomUserDetails principal() {
        User user = new User();
        user.setId(1L);
        user.setDisplayName("alice");
        return CustomUserDetails.from(user, "alice@test.com", "hash", true);
    }

    // ---------------- POST /api/auth/send-verification ----------------

    @Test
    void sendVerificationEmail_shouldReturn200AndCallService() throws Exception {
        mockMvc.perform(post("/api/auth/send-verification").with(user(principal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Письмо для подтверждения отправлено"));

        verify(emailVerificationService).sendVerificationEmail(1L);
    }

    @Test
    void sendVerificationEmail_withoutAuth_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/auth/send-verification"))
                .andExpect(status().isUnauthorized());

        verify(emailVerificationService, never()).sendVerificationEmail(anyLong());
    }

    @Test
    void sendVerificationEmail_whenEmailAlreadyVerified_shouldReturn400() throws Exception {
        doThrow(new BadRequestException("Email уже подтвержден"))
                .when(emailVerificationService).sendVerificationEmail(1L);

        mockMvc.perform(post("/api/auth/send-verification").with(user(principal())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email уже подтвержден"));
    }

    @Test
    void sendVerificationEmail_whenEmailNotAttached_shouldReturn404() throws Exception {
        doThrow(new ResourceNotFoundException("Email не привязан к аккаунту"))
                .when(emailVerificationService).sendVerificationEmail(1L);

        mockMvc.perform(post("/api/auth/send-verification").with(user(principal())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Email не привязан к аккаунту"));
    }

    // ---------------- POST /api/auth/verify-email ----------------

    @Test
    void verifyEmail_shouldBePublicAndReturn200() throws Exception {
        VerifyEmailRequest request = new VerifyEmailRequest("raw-token");

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Email успешно подтвержден"));

        verify(emailVerificationService).verifyEmail("raw-token");
    }

    @Test
    void verifyEmail_whenTokenBlank_shouldReturn400WithFieldError() throws Exception {
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.token").value("token обязателен"));

        verify(emailVerificationService, never()).verifyEmail(anyString());
    }

    @Test
    void verifyEmail_whenTokenInvalid_shouldReturn400() throws Exception {
        doThrow(new BadRequestException("Недействительная или просроченная ссылка"))
                .when(emailVerificationService).verifyEmail("bad-token");

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"bad-token\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Недействительная или просроченная ссылка"));
    }
}
