package cl.nutrivida.repository;

import cl.nutrivida.dto.DatosAgenda.*;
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

    public boolean tieneFicha(String id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT COUNT(*) > 0 FROM perfiles_profesionales WHERE profesional_id = ?", Boolean.class, id));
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
                SELECT c.* FROM citas c
                WHERE
                """ + " " + condicion + " ORDER BY c.fecha, c.hora, c.id", (fila, numero) -> new Cita(
                fila.getString("id"), fila.getString("paciente_id"), fila.getString("profesional_id"),
                fila.getString("servicio_id"), fila.getObject("fecha", LocalDate.class),
                fila.getObject("hora", LocalTime.class), fila.getString("motivo"), fila.getString("estado"),
                fila.getInt("duracion_minutos"), fila.getString("servicio_nombre"), fila.getBigDecimal("servicio_precio"),
                fila.getString("servicio_tipo"), fila.getString("servicio_modalidad"), fila.getLong("version"), null, null),
                parametros);
    }

    public void crearCita(Cita cita) {
        jdbc.update("""
                INSERT INTO citas (paciente_id, profesional_id, servicio_id, fecha, hora, motivo, estado,
                                   duracion_minutos, servicio_nombre, servicio_precio, servicio_tipo, servicio_modalidad, id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, cita.pacienteId(), cita.profesionalId(), cita.servicioId(), cita.fecha(), cita.hora(),
                cita.motivo(), cita.estado(), cita.duracionMinutos(), cita.servicioNombre(), cita.precio(),
                cita.servicioTipo(), cita.servicioModalidad(), cita.id());
    }

    public boolean reprogramar(Cita cita, long versionAnterior) {
        return jdbc.update("""
                UPDATE citas SET profesional_id = ?, servicio_id = ?, fecha = ?, hora = ?, motivo = ?, estado = ?,
                                 duracion_minutos = ?, servicio_nombre = ?, servicio_precio = ?, servicio_tipo = ?,
                                 servicio_modalidad = ?, version = version + 1
                WHERE id = ? AND paciente_id = ? AND version = ?
                """, cita.profesionalId(), cita.servicioId(), cita.fecha(), cita.hora(), cita.motivo(), cita.estado(),
                cita.duracionMinutos(), cita.servicioNombre(), cita.precio(), cita.servicioTipo(), cita.servicioModalidad(),
                cita.id(), cita.pacienteId(), versionAnterior) == 1;
    }

    public boolean estado(String id, String estado, long version) {
        return jdbc.update("UPDATE citas SET estado = ?, version = version + 1 WHERE id = ? AND version = ?",
                estado, id, version) == 1;
    }

    public boolean tieneAtencionPresencial(String pacienteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT COUNT(*) > 0 FROM citas WHERE paciente_id = ? AND estado = 'ATENDIDA'
                    AND UPPER(TRIM(servicio_tipo)) = 'CONSULTA' AND UPPER(TRIM(servicio_modalidad)) = 'PRESENCIAL'
                """, Boolean.class, pacienteId));
    }

    public boolean tieneCitasActivasPaciente(String pacienteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT COUNT(*) > 0 FROM citas WHERE paciente_id = ?
                    AND estado NOT IN ('ATENDIDA', 'CANCELADA', 'INASISTENCIA')
                """, Boolean.class, pacienteId));
    }

    public void bloquear() {
        jdbc.queryForObject("SELECT id FROM bloqueo_agenda WHERE id = 1 FOR UPDATE", Integer.class);
    }

    public List<String> pacientesAsignados(String profesionalId) {
        return jdbc.queryForList("""
                SELECT DISTINCT paciente_id FROM citas WHERE profesional_id = ? AND estado <> 'CANCELADA'
                """, String.class, profesionalId);
    }

    public boolean tieneCitasActivas(String profesionalId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT COUNT(*) > 0 FROM citas WHERE profesional_id = ?
                    AND estado NOT IN ('ATENDIDA', 'CANCELADA', 'INASISTENCIA')
                """, Boolean.class, profesionalId));
    }

    public boolean asignado(String profesionalId, String pacienteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT COUNT(*) > 0 FROM citas WHERE profesional_id = ? AND paciente_id = ?
                               AND estado <> 'CANCELADA'
                """, Boolean.class, profesionalId, pacienteId));
    }
}
