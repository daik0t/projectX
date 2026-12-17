package database.projectx.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Тело запроса на подтверждение email по одноразовому токену из письма.
 */
@Schema(description = "Одноразовый токен подтверждения email из ссылки в письме")
public record VerifyEmailRequest(

        @Schema(
                description = """
                        Токен из query-параметра `token` ссылки подтверждения.
                        Одноразовый, живёт 24 часа; после успешного подтверждения
                        повторное использование вернёт `400`""",
                example = "9xJ2kL7pQwErTyUiOpAsDfGhJkLzXcVbNm1234567",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "token обязателен")
        String token
) {
}
