package cl.nutrivida.repository;

import cl.nutrivida.config.EsquemaHistorial;
import cl.nutrivida.dto.DatosAgenda.Medicion;
import cl.nutrivida.dto.DatosAgenda.MedicionDatos;
import cl.nutrivida.dto.DatosAgenda.Plan;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.assertj.core.api.Assertions.assertThat;

class HistorialRepositoryTest {
    private static final LocalDate FECHA = LocalDate.of(2026, 5, 10);
    private EmbeddedDatabase base;
    private JdbcTemplate jdbc;
    private HistorialRepository historial;

    @BeforeEach
    void iniciar() {
        base = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .generateUniqueName(true).addScript("classpath:schema.sql").build();
        jdbc = new JdbcTemplate(base);
        historial = new HistorialRepository(jdbc);
    }

    @AfterEach
    void cerrar() {
        base.shutdown();
    }

    @Test
    void respetaElOrdenDeIngresoAunqueLosIdentificadoresSeanInversos() {
        historial.guardarMedicion("z", "NUT", datos(61), true, false);
        historial.guardarMedicion("a", "NUT", datos(62), true, false);
        historial.guardarMedicion("z", "NUT", datos(60), false, false);
        var mediciones = historial.mediciones("paciente_id = ?", "PAC");
        assertThat(mediciones).extracting(Medicion::id).containsExactly("z", "a");
        assertThat(mediciones.get(1).peso()).isEqualByComparingTo("62");
        assertThat(mediciones.get(1).imc()).isEqualByComparingTo("24.22");
    }

    @Test
    void conservaElNombreDelAutorYElOrdenDeLosPlanesDelDia() {
        Plan primero = new Plan("z", "PAC", "NUT", "Profesional", FECHA, "Primer plan");
        Plan segundo = new Plan("a", "PAC", "ADM", "Administrador", FECHA, "Segundo plan");
        historial.crearPlan(primero);
        historial.crearPlan(segundo);
        assertThat(historial.planes("paciente_id = ?", "PAC")).containsExactly(primero, segundo);
    }

    @Test
    void adaptaLasTablasAnterioresSinDuplicarNiPerderRegistrosAlReiniciar() {
        jdbc.execute("ALTER TABLE mediciones DROP COLUMN orden_creacion");
        jdbc.execute("ALTER TABLE planes_nutricionales DROP COLUMN orden_creacion");
        jdbc.execute("ALTER TABLE planes_nutricionales DROP COLUMN profesional_nombre");
        historial.guardarMedicion("z", "NUT", datos(61), true, false);
        jdbc.update("INSERT INTO planes_nutricionales (id, paciente_id, profesional_id, fecha, contenido) VALUES (?, ?, ?, ?, ?)",
                "z", "PAC", "NUT", FECHA, "Plan anterior");

        EsquemaHistorial esquema = new EsquemaHistorial(jdbc);
        esquema.preparar();
        historial.guardarMedicion("a", "NUT", datos(62), true, false);
        historial.crearPlan(new Plan("a", "PAC", "NUT", "Profesional", FECHA, "Plan posterior"));
        esquema.preparar();

        assertThat(historial.mediciones("paciente_id = ?", "PAC")).extracting(Medicion::id).containsExactly("z", "a");
        assertThat(historial.planes("paciente_id = ?", "PAC")).extracting(Plan::contenido)
                .containsExactly("Plan anterior", "Plan posterior");
    }

    private MedicionDatos datos(int peso) {
        return new MedicionDatos("PAC", FECHA, BigDecimal.valueOf(peso), BigDecimal.valueOf(160), BigDecimal.valueOf(75));
    }
}
