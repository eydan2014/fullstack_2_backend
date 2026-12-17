package cl.nutrivida.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class DatosAgenda {
    private DatosAgenda() {}

    public record Horario(@Min(1) @Max(7) int dia, @NotNull LocalTime inicio, @NotNull LocalTime fin) {}
    public record Horarios(@NotNull @Size(max = 7) List<@NotNull @Valid Horario> horarios) {}
    public record Ficha(@NotNull @Size(max = 100) String especialidad, @NotNull @Size(max = 500) String descripcion) {}
    public record Profesional(String id, String nombre, Ficha ficha, List<Horario> horarios) {}
    public record Paciente(String id, String nombre) {}

    public record Solicitud(@Size(max = 36) String pacienteId,
                            @NotBlank @Size(max = 36) String profesionalId,
                            @NotBlank @Size(max = 255) String servicioId,
                            @NotNull LocalDate fecha, @NotNull LocalTime hora,
                            @NotBlank @Size(max = 300) String motivo, @PositiveOrZero Long version) {}

    public record Cita(String id, String pacienteId, String profesionalId, String servicioId,
                       LocalDate fecha, LocalTime hora, String motivo, String estado,
                       int duracionMinutos, String servicioNombre, BigDecimal precio, String servicioTipo,
                       String servicioModalidad, long version, String pacienteNombre, String profesionalNombre) {
        public Cita conNombres(String paciente, String profesional) {
            return new Cita(id, pacienteId, profesionalId, servicioId, fecha, hora, motivo, estado,
                    duracionMinutos, servicioNombre, precio, servicioTipo, servicioModalidad, version, paciente, profesional);
        }
    }

    public record Estado(@NotBlank @Pattern(regexp = "CONFIRMADA|CANCELADA|ATENDIDA|INASISTENCIA") String estado,
                         @NotNull @PositiveOrZero Long version) {}
}
