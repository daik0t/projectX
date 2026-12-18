package database.projectx.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import database.projectx.dto.AddEmailRequest;
import database.projectx.dto.UserResponse;
import database.projectx.exception.BadRequestException;
import database.projectx.exception.DuplicateResourceException;
import database.projectx.model.User;
import database.projectx.security.CustomUserDetails;
import database.projectx.service.UserService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc 
class UserControllerTest {

    @Autowired 
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean 
    private UserService userService;

    private CustomUserDetails principal() {
        User user = new User();
        user.setId(1L);
        user.setDisplayName("alice");
        return CustomUserDetails.from(user, "alice@test.com", "hash", true);
    }

    @Test
    void getMe_shouldReturnUserProfile() throws Exception {
        UserResponse mockResponse = new UserResponse(
                1L, "alice", "alice@test.com", true, LocalDateTime.now()
        );
        
        when(userService.getMe(any())).thenReturn(mockResponse);

        mockMvc.perform(get("/api/users/me").with(user(principal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.displayName").value("alice"));
    }

    @Test
    void getMe_withoutAuth_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    // ---------------- POST /api/users/me/email ----------------

    @Test
    void attachEmail_shouldReturn200AndCallService() throws Exception {
        AddEmailRequest request = new AddEmailRequest("new@test.com");

        mockMvc.perform(post("/api/users/me/email")
                        .with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Письмо для подтверждения отправлено на new@test.com"));

        verify(userService).attachEmail(1L, "new@test.com");
    }

    @Test
    void attachEmail_withoutAuth_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/users/me/email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@test.com\"}"))
                .andExpect(status().isUnauthorized());

        verify(userService, never()).attachEmail(anyLong(), anyString());
    }

    @Test
    void attachEmail_withInvalidEmail_shouldReturn400WithFieldError() throws Exception {
        mockMvc.perform(post("/api/users/me/email")
                        .with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.email").value("некорректный email"));

        verify(userService, never()).attachEmail(anyLong(), anyString());
    }

    @Test
    void attachEmail_withBlankEmail_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/users/me/email")
                        .with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest());

        verify(userService, never()).attachEmail(anyLong(), anyString());
    }

    @Test
    void attachEmail_whenEmailAlreadyUsed_shouldReturn409() throws Exception {
        doThrow(new DuplicateResourceException("email", "Этот email уже используется"))
                .when(userService).attachEmail(1L, "used@test.com");

        mockMvc.perform(post("/api/users/me/email")
                        .with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"used@test.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Этот email уже используется"))
                .andExpect(jsonPath("$.details.field").value("email"));
    }

    @Test
    void attachEmail_whenAlreadyVerified_shouldReturn400() throws Exception {
        doThrow(new BadRequestException("У вас уже есть подтвержденный email"))
                .when(userService).attachEmail(1L, "new@test.com");

        mockMvc.perform(post("/api/users/me/email")
                        .with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@test.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("У вас уже есть подтвержденный email"));
    }
}