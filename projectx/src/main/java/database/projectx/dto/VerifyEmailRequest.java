package database.projectx.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyEmailRequest (
    @NotBlank(message = "token обязателен")
    String token
) {}
