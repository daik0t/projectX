package database.projectx.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Тело запроса на привязку нового email к аккаунту.
 */
@Schema(description = "Email, который нужно привязать к аккаунту")
public record AddEmailRequest(

        @Schema(
                description = """
                        Новый email. Должен быть уникальным: если адрес уже используется
                        (в том числе текущий email этого же аккаунта) — вернётся `409`.
                        После сохранения на адрес отправляется письмо со ссылкой подтверждения""",
                example = "alice@example.com",
                format = "email",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "email обязателен")
        @Email(message = "некорректный email")
        String email
) {
}
