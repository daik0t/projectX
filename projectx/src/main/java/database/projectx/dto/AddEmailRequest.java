package database.projectx.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AddEmailRequest(
    @NotBlank(message = "email обязателен") 
    @Email(message = "некорректный email")
    String email
) {

}
