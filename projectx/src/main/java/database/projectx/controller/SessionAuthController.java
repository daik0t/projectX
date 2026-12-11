package database.projectx.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import database.projectx.dto.AuthResponse;
import database.projectx.dto.SessionResponse;
import database.projectx.dto.LoginRequest;
import database.projectx.security.AuthCookieService;
import database.projectx.service.LoginService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/session")
@Tag(name = "Cookie-аутентификация", description = "HttpOnly-cookie сессия для SPA")
public class SessionAuthController {

    private static final long SESSION_SECONDS = 86400L;

    private final LoginService loginService;
    private final AuthCookieService authCookieService;

    public SessionAuthController(LoginService loginService, AuthCookieService authCookieService) {
        this.loginService = loginService;
        this.authCookieService = authCookieService;
    }

    @PostMapping(value = "/login", produces = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirements
    @Operation(
            summary = "Вход через cookie",
            description = "Проверяет credentials, кладёт JWT в httpOnly cookie и возвращает только пользователя."
    )
    public ResponseEntity<SessionResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response
    ) {
        AuthResponse auth = loginService.login(request);
        authCookieService.setToken(response, auth.accessToken(), SESSION_SECONDS);

        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new SessionResponse(auth.user(), SESSION_SECONDS));
    }

    @PostMapping("/logout")
    @SecurityRequirements
    @Operation(summary = "Выход из Cookie-сессии", description = "Удаляет httpOnly cookie с JWT.")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        authCookieService.clear(response);
        return ResponseEntity.noContent()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();
    }
}
