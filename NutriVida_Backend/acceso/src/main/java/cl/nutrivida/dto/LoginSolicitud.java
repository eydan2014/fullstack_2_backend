package cl.nutrivida.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record LoginSolicitud(
        @NotBlank(message = "Ingresa el correo.")
        @Email(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+", message = "Ingresa un correo válido.")
        @Size(max = 254, message = "El correo debe tener como máximo 254 caracteres.")
        String correo,

        @NotBlank(message = "Ingresa la clave.")
        @Size(max = 72, message = "La clave debe tener como máximo 72 caracteres.")
        @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        String clave
) {
    public LoginSolicitud {
        correo = correo == null || correo.isBlank() ? null : correo.strip().toLowerCase(Locale.ROOT);
    }
}
