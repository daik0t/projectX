package database.projectx.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import database.projectx.dto.AuthResponse;
import database.projectx.dto.LoginRequest;
import database.projectx.dto.UserResponse;
import database.projectx.service.LoginService;

@SpringBootTest
@AutoConfigureMockMvc
class SessionAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private LoginService loginService;

    @Test
    void login_shouldSetHttpOnlyCookieAndHideToken() throws Exception {
        LoginRequest request = new LoginRequest("alice@test.com", "password123");
        UserResponse user = new UserResponse(1L, "alice", "alice@test.com", true, LocalDateTime.now());
        when(loginService.login(any())).thenReturn(AuthResponse.of("jwt-token", 86400L, user));

        mockMvc.perform(post("/api/auth/session/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("access_token"))
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(jsonPath("$.user.displayName").value("alice"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void logout_shouldClearCookie() throws Exception {
        mockMvc.perform(post("/api/auth/session/logout"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("access_token", 0));
    }
}
