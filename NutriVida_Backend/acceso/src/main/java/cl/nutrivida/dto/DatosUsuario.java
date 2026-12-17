package cl.nutrivida.dto;

import cl.nutrivida.model.Rol;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record DatosUsuario(
        @NotBlank(message = "Ingresa el nombre.")
        @Size(min = 3, max = 100, message = "El nombre debe tener de 3 a 100 caracteres.")
        String nombre,
        @NotBlank(message = "Ingresa el correo.")
        @Email(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+", message = "Ingresa un correo válido.")
        @Size(max = 254, message = "El correo debe tener como máximo 254 caracteres.")
        String correo,
        @Size(max = 20, message = "Ingresa un RUT válido.") String rut,
        @Size(max = 13, message = "Ingresa de 9 a 12 dígitos, con + opcional.") String telefono,
        @Size(min = 8, max = 72, message = "La clave debe tener entre 8 y 72 caracteres.")
        @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        String clave,
        @NotNull(message = "Selecciona un rol.") Rol rol
) {
    public DatosUsuario {
        nombre = nombre == null ? null : nombre.strip();
        correo = correo == null || correo.isBlank() ? null : correo.strip().toLowerCase(Locale.ROOT);
        rut = rut == null || rut.isBlank() ? null : rut.strip();
        telefono = telefono == null || telefono.isBlank() ? null : telefono.strip();
        clave = clave == null || clave.isEmpty() ? null : clave;
    }
}
