package cl.nutrivida.repository;

import cl.nutrivida.dto.DatosAgenda.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class HistorialRepository {
    private final JdbcTemplate jdbc;

    public HistorialRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Medicion> mediciones(String condicion, Object... parametros) {
        return jdbc.query("SELECT * FROM mediciones WHERE " + condicion + " ORDER BY fecha, orden_creacion", (fila, numero) -> {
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
        return jdbc.query("SELECT * FROM planes_nutricionales WHERE " + condicion + " ORDER BY fecha, orden_creacion",
                (fila, numero) -> new Plan(fila.getString("id"), fila.getString("paciente_id"),
                        fila.getString("profesional_id"), fila.getString("profesional_nombre"), fila.getObject("fecha", LocalDate.class),
                        fila.getString("contenido")), parametros);
    }

    public void crearPlan(Plan plan) {
        jdbc.update("""
                INSERT INTO planes_nutricionales (id, paciente_id, profesional_id, profesional_nombre, fecha, contenido)
                VALUES (?, ?, ?, ?, ?, ?)
                """, plan.id(), plan.pacienteId(), plan.profesionalId(), plan.profesionalNombre(), plan.fecha(), plan.contenido());
    }
}
