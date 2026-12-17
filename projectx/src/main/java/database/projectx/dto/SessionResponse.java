package database.projectx.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cookie-сессия: JWT остаётся в httpOnly cookie, клиент получает только пользователя")
public record SessionResponse(
        @Schema(description = "Данные пользователя", requiredMode = Schema.RequiredMode.REQUIRED)
        UserResponse user,

        @Schema(description = "Время жизни cookie в секундах", example = "86400")
        long expiresIn
) {
}
