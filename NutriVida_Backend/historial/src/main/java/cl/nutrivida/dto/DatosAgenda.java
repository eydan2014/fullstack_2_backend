package cl.nutrivida.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class DatosAgenda {
    private DatosAgenda() {}

    public record MedicionDatos(@NotBlank @Size(max = 36) String pacienteId, @NotNull LocalDate fecha,
                               @NotNull @DecimalMin("2") @DecimalMax("350") @Digits(integer = 3, fraction = 2) BigDecimal peso,
                               @NotNull @DecimalMin("40") @DecimalMax("250") @Digits(integer = 3, fraction = 2) BigDecimal altura,
                               @NotNull @DecimalMin("20") @DecimalMax("250") @Digits(integer = 3, fraction = 2) BigDecimal cintura) {}

    public record Medicion(String id, String pacienteId, String profesionalId, LocalDate fecha,
                          BigDecimal peso, BigDecimal altura, BigDecimal cintura, BigDecimal imc) {}
    public record PlanDatos(@NotBlank @Size(max = 36) String pacienteId, @NotBlank @Size(max = 3000) String contenido) {}
    public record Plan(String id, String pacienteId, String profesionalId, String profesionalNombre,
                       LocalDate fecha, String contenido) {}
    public record Historial(List<Medicion> mediciones, List<Plan> planes) {}
}
