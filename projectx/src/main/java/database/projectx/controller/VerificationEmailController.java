package database.projectx.controller;

import database.projectx.dto.VerifyEmailRequest;
import database.projectx.security.CustomUserDetails;
import database.projectx.service.EmailVerificationService;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import database.projectx.config.OpenApiExamples;
import database.projectx.dto.MessageResponse;
import database.projectx.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;


/**
 * Подтверждение email: отправка письма со ссылкой и подтверждение по токену.
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Подтверждение email", description = "Отправка письма и подтверждение email")
public class VerificationEmailController {

    private final EmailVerificationService emailVerificationService;

    VerificationEmailController(EmailVerificationService emailVerificationService) {
        this.emailVerificationService = emailVerificationService;
    }

    @PostMapping("/send-verification")
    @Operation(
            summary = "Отправить письмо для подтверждения email",
            description = """
                    Отправляет на привязанный к аккаунту email письмо со ссылкой подтверждения.
                    Перед отправкой все ранее выданные токены подтверждения этого email удаляются,
                    затем создаётся новый токен (живёт 24 часа) и ссылка вида
                    `{app.frontend-url}/verify-email?token=<token>`.

                    Если email ещё не привязан или уже подтверждён — вернётся ошибка.
                    Доступно только владельцу аккаунта (нужен JWT).""")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Письмо отправлено (или поставлено в отправку почтовым сервером)",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = MessageResponse.class),
                            examples = @ExampleObject(name = "Письмо отправлено", value = """
                                    {
                                      "message": "Письмо для подтверждения отправлено"
                                    }
                                    """))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Email уже подтверждён — повторная отправка не требуется",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiError.class),
                            examples = @ExampleObject(name = "Email уже подтверждён", value = """
                                    {
                                      "timestamp": "2026-12-17T15:30:00.123",
                                      "status": 400,
                                      "error": "Bad Request",
                                      "message": "Email уже подтвержден",
                                      "details": null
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
                    responseCode = "404",
                    description = "К аккаунту не привязан email",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiError.class),
                            examples = @ExampleObject(name = "Email не привязан", value = """
                                    {
                                      "timestamp": "2026-12-17T15:30:00.123",
                                      "status": 404,
                                      "error": "Not Found",
                                      "message": "Email не привязан к аккаунту",
                                      "details": null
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
    public ResponseEntity<Map<String, String>> sendVerificationEmail(
            @Parameter(hidden = true) @AuthenticationPrincipal CustomUserDetails principal) {
        emailVerificationService.sendVerificationEmail(principal.getId());

        return ResponseEntity.ok(Map.of("message", "Письмо для подтверждения отправлено"));
    }

    @PostMapping("/verify-email")
    @SecurityRequirements
    @Operation(
            summary = "Подтвердить email по токену",
            description = """
                    Проверяет одноразовый токен из письма и помечает email пользователя
                    подтверждённым (`emailVerified = true`). Токен живёт 24 часа и сгорает
                    после первого успешного использования.

                    Эндпоинт публичный: JWT не требуется, rate limit не применяется.
                    Ссылка из письма `send-verification` ведёт на `/verify-email?token=...`,
                    а ссылка из `POST /api/users/me/email` — на `/verify?token=...`.""")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Email подтверждён",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = MessageResponse.class),
                            examples = @ExampleObject(name = "Email подтверждён", value = """
                                    {
                                      "message": "Email успешно подтвержден"
                                    }
                                    """))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Ошибка валидации или недействительный/просроченный/использованный токен",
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
                                                "token": "token обязателен"
                                              }
                                            }
                                            """),
                                    @ExampleObject(name = "Токен не найден", value = """
                                            {
                                              "timestamp": "2026-12-17T15:30:00.123",
                                              "status": 400,
                                              "error": "Bad Request",
                                              "message": "Недействительная ссылка",
                                              "details": null
                                            }
                                            """),
                                    @ExampleObject(name = "Email уже подтверждён", value = """
                                            {
                                              "timestamp": "2026-12-17T15:30:00.123",
                                              "status": 400,
                                              "error": "Bad Request",
                                              "message": "Email уже был подтвержден",
                                              "details": null
                                            }
                                            """),
                                    @ExampleObject(name = "Ссылка просрочена", value = """
                                            {
                                              "timestamp": "2026-12-17T15:30:00.123",
                                              "status": 400,
                                              "error": "Bad Request",
                                              "message": "Срок действия ссылки истек",
                                              "details": null
                                            }
                                            """),
                                    @ExampleObject(name = "Ссылка уже использована (гонка)", value = """
                                            {
                                              "timestamp": "2026-12-17T15:30:00.123",
                                              "status": 400,
                                              "error": "Bad Request",
                                              "message": "Ссылка была уже использована",
                                              "details": null
                                            }
                                            """)
                            })),
            @ApiResponse(
                    responseCode = "500",
                    description = "Внутренняя ошибка сервера",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiError.class),
                            examples = @ExampleObject(name = "Внутренняя ошибка", value = OpenApiExamples.INTERNAL_ERROR)))
    })
    public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verifyEmail(request.token());
        return ResponseEntity.ok(Map.of("message", "Email успешно подтвержден"));
    }
}
