package database.projectx.controller;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import database.projectx.config.OpenApiExamples;
import database.projectx.dto.AddEmailRequest;
import database.projectx.dto.MessageResponse;
import database.projectx.dto.UserResponse;
import database.projectx.exception.ApiError;
import database.projectx.security.CustomUserDetails;
import database.projectx.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users/me")
@Tag(name = "Пользователи", description = "Профиль текущего пользователя")
public class UserController {

    private final UserService userService;

    public UserController(
            UserService userService
    ) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(
            summary = "Профиль текущего пользователя",
            description = """
                    Возвращает данные пользователя, которому принадлежит JWT из заголовка
                    `Authorization`. Других пользователей через API посмотреть нельзя.""")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Данные текущего пользователя",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = UserResponse.class),
                            examples = @ExampleObject(name = "Профиль пользователя", value = """
                                    {
                                      "id": 1,
                                      "displayName": "alice",
                                      "email": "alice@example.com",
                                      "emailVerified": true,
                                      "createdAt": "2026-11-26T15:30:00"
                                    }
                                    """))),
            @ApiResponse(
                    responseCode = "401",
                    description = "JWT отсутствует, битый или просрочен",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(type = "object", description = "Короткий формат ошибки без timestamp"),
                            examples = @ExampleObject(name = "Требуется авторизация", value = OpenApiExamples.UNAUTHORIZED))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Внутренняя ошибка сервера (например, пользователь из токена не найден в БД)",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiError.class),
                            examples = @ExampleObject(name = "Внутренняя ошибка", value = OpenApiExamples.INTERNAL_ERROR)))
    })
    public ResponseEntity<UserResponse> me(
            @Parameter(hidden = true) Authentication authentication) {
        UserResponse userResponse = userService.getMe(authentication);
        return ResponseEntity.ok(userResponse);
    }

    @PostMapping("/email")
    @Operation(
            summary = "Привязать email к аккаунту",
            description = """
                    Привязывает новый email к текущему аккаунту (удобно для OAuth-пользователей
                    без email или для замены неподтверждённого адреса), затем отправляет на него
                    письмо со ссылкой подтверждения.

                    При сохранении email помечается неподтверждённым (`emailVerified = false`),
                    старые токены подтверждения удаляются, создаётся новый токен на 24 часа.
                    Ссылка в письме ведёт на `{app.frontend-url}/verify?token=<token>`
                    (в отличие от `/verify-email?token=...` у `POST /api/auth/send-verification`).

                    Ограничения: если адрес уже есть в системе (включая текущий email этого же
                    аккаунта) — `409`; если у аккаунта уже есть подтверждённый email — `400`.""")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Email привязан, письмо со ссылкой подтверждения отправлено",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = MessageResponse.class),
                            examples = @ExampleObject(name = "Письмо отправлено", value = """
                                    {
                                      "message": "Письмо для подтверждения отправлено на alice@example.com"
                                    }
                                    """))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Ошибка валидации email или у аккаунта уже есть подтверждённый email",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiError.class),
                            examples = {
                                    @ExampleObject(name = "Ошибка валидации", value = """
                                            {
                                              "timestamp": "2026-12-17T15:30:00.123",
                                              "status": 400,
                                              "error": "Validation failed",
                                              "message": "Неккоректные данные запроса",
                                              "details": {
                                                "email": "некорректный email"
                                              }
                                            }
                                            """),
                                    @ExampleObject(name = "Email уже подтверждён", value = """
                                            {
                                              "timestamp": "2026-12-17T15:30:00.123",
                                              "status": 400,
                                              "error": "Bad Request",
                                              "message": "У вас уже есть подтвержденный email",
                                              "details": null
                                            }
                                            """)
                            })),
            @ApiResponse(
                    responseCode = "401",
                    description = "JWT отсутствует, битый или просрочен",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(type = "object", description = "Короткий формат ошибки без timestamp"),
                            examples = @ExampleObject(name = "Требуется авторизация", value = OpenApiExamples.UNAUTHORIZED))),
            @ApiResponse(
                    responseCode = "409",
                    description = "Email уже используется другим аккаунтом (или этим же)",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiError.class),
                            examples = @ExampleObject(name = "Email уже используется", value = """
                                    {
                                      "timestamp": "2026-12-17T15:30:00.123",
                                      "status": 409,
                                      "error": "Conflict",
                                      "message": "Этот email уже используется",
                                      "details": {
                                        "field": "email"
                                      }
                                    }
                                    """))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Внутренняя ошибка сервера, в том числе ошибка отправки письма (SMTP)",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiError.class),
                            examples = @ExampleObject(name = "Внутренняя ошибка", value = OpenApiExamples.INTERNAL_ERROR)))
    })
    public ResponseEntity<Map<String, String>> attachEmail(
            @Parameter(hidden = true) @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody AddEmailRequest request) {
        userService.attachEmail(principal.getId(), request.email());
        return ResponseEntity.ok(Map.of("message", "Письмо для подтверждения отправлено на " + request.email()));
    }

}
