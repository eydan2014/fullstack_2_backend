package cl.nutrivida.repository;

import cl.nutrivida.dto.DatosAgenda.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AgendaRepository {
    private final JdbcTemplate jdbc;

    public AgendaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Ficha ficha(String id) {
        return jdbc.query("SELECT especialidad, descripcion FROM perfiles_profesionales WHERE profesional_id = ?",
                (fila, numero) -> new Ficha(fila.getString("especialidad"), fila.getString("descripcion")), id)
                .stream().findFirst().orElse(new Ficha("", ""));
    }

    public void guardarFicha(String id, Ficha ficha) {
        jdbc.update("DELETE FROM perfiles_profesionales WHERE profesional_id = ?", id);
        jdbc.update("INSERT INTO perfiles_profesionales (profesional_id, especialidad, descripcion) VALUES (?, ?, ?)",
                id, ficha.especialidad().strip(), ficha.descripcion().strip());
    }

    public List<Horario> horarios(String id) {
        return jdbc.query("SELECT dia, inicio, fin FROM horarios_profesionales WHERE profesional_id = ? ORDER BY dia",
                (fila, numero) -> new Horario(fila.getInt("dia"), fila.getObject("inicio", LocalTime.class),
                        fila.getObject("fin", LocalTime.class)), id);
    }

    public void guardarHorarios(String id, List<Horario> horarios) {
        jdbc.update("DELETE FROM horarios_profesionales WHERE profesional_id = ?", id);
        for (Horario horario : horarios) {
            jdbc.update("INSERT INTO horarios_profesionales (profesional_id, dia, inicio, fin) VALUES (?, ?, ?, ?)",
                    id, horario.dia(), horario.inicio(), horario.fin());
        }
    }

    public List<Cita> citas(String condicion, Object... parametros) {
        return jdbc.query("""
                SELECT c.*, s.nombre AS servicio_nombre, s.precio
                FROM citas c JOIN servicios s ON s.id = c.servicio_id
                WHERE
                """ + " " + condicion + " ORDER BY c.fecha, c.hora, c.id", (fila, numero) -> new Cita(
                fila.getString("id"), fila.getString("paciente_id"), fila.getString("profesional_id"),
                fila.getString("servicio_id"), fila.getObject("fecha", LocalDate.class),
                fila.getObject("hora", LocalTime.class), fila.getString("motivo"), fila.getString("estado"),
                fila.getInt("duracion_minutos"), fila.getString("servicio_nombre"), fila.getBigDecimal("precio")),
                parametros);
    }

    public void guardarCita(Cita cita, boolean nueva) {
        String sql = nueva ? """
                INSERT INTO citas (paciente_id, profesional_id, servicio_id, fecha, hora, motivo, estado,
                                   duracion_minutos, id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """ : """
                UPDATE citas SET paciente_id = ?, profesional_id = ?, servicio_id = ?, fecha = ?, hora = ?,
                                 motivo = ?, estado = ?, duracion_minutos = ? WHERE id = ?
                """;
        jdbc.update(sql, cita.pacienteId(), cita.profesionalId(), cita.servicioId(), cita.fecha(), cita.hora(),
                cita.motivo(), cita.estado(), cita.duracionMinutos(), cita.id());
    }

    public void estado(String id, String estado) {
        jdbc.update("UPDATE citas SET estado = ? WHERE id = ?", estado, id);
    }

    public boolean tieneAtencionPresencial(String pacienteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM citas c JOIN servicios s ON s.id = c.servicio_id
                    WHERE c.paciente_id = ? AND c.estado = 'ATENDIDA' AND UPPER(s.modalidad) LIKE 'PRESENCIAL%')
                """, Boolean.class, pacienteId));
    }

    public List<Paciente> pacientes(String profesionalId) {
        String consulta = "SELECT id, nombre FROM usuarios u WHERE rol = 'PACIENTE' AND activo = TRUE";
        String asignacion = """
                 AND EXISTS (SELECT 1 FROM citas WHERE paciente_id = u.id AND profesional_id = ?
                             AND estado <> 'CANCELADA')
                """;
        return jdbc.query(consulta + (profesionalId == null ? "" : asignacion) + " ORDER BY nombre, id",
                (fila, numero) -> new Paciente(fila.getString("id"), fila.getString("nombre")),
                profesionalId == null ? new Object[0] : new Object[]{profesionalId});
    }

    public List<Medicion> mediciones(String condicion, Object... parametros) {
        return jdbc.query("SELECT * FROM mediciones WHERE " + condicion + " ORDER BY fecha, id", (fila, numero) -> {
            BigDecimal peso = fila.getBigDecimal("peso");
            BigDecimal altura = fila.getBigDecimal("altura");
            BigDecimal imc = peso.divide(altura.movePointLeft(2).pow(2), 2, RoundingMode.HALF_UP);
            return new Medicion(fila.getString("id"), fila.getString("paciente_id"),
                    fila.getString("profesional_id"), fila.getObject("fecha", LocalDate.class),
                    peso, altura, fila.getBigDecimal("cintura"), imc);
        }, parametros);
    }

    public int guardarMedicion(String id, String profesional, MedicionDatos datos, boolean nueva, boolean admin) {
        if (nueva) {
            return jdbc.update("""
                    INSERT INTO mediciones (id, paciente_id, profesional_id, fecha, peso, altura, cintura)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, id, datos.pacienteId(), profesional, datos.fecha(), datos.peso(), datos.altura(), datos.cintura());
        }
        return jdbc.update("""
                UPDATE mediciones SET fecha = ?, peso = ?, altura = ?, cintura = ?
                WHERE id = ? AND paciente_id = ? AND (profesional_id = ? OR ? = TRUE)
                """, datos.fecha(), datos.peso(), datos.altura(), datos.cintura(), id, datos.pacienteId(), profesional, admin);
    }

    public List<Plan> planes(String condicion, Object... parametros) {
        return jdbc.query("SELECT * FROM planes_nutricionales WHERE " + condicion + " ORDER BY fecha, id",
                (fila, numero) -> new Plan(fila.getString("id"), fila.getString("paciente_id"),
                        fila.getString("profesional_id"), fila.getObject("fecha", LocalDate.class),
                        fila.getString("contenido")), parametros);
    }

    public void crearPlan(Plan plan) {
        jdbc.update("""
                INSERT INTO planes_nutricionales (id, paciente_id, profesional_id, fecha, contenido)
                VALUES (?, ?, ?, ?, ?)
                """, plan.id(), plan.pacienteId(), plan.profesionalId(), plan.fecha(), plan.contenido());
    }
}
