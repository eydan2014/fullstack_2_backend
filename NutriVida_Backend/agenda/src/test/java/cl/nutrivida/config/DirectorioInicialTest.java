package cl.nutrivida.config;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DirectorioInicialTest {
    @Test
    void completaLaReservaAnteriorSoloUnaVez() {
        var base = new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build();
        try {
            var jdbc = new JdbcTemplate(base);
            jdbc.execute("CREATE TABLE citas (servicio_id VARCHAR(5))");
            jdbc.execute("CREATE TABLE servicios (id VARCHAR(5), nombre VARCHAR(50), tipo VARCHAR(30), modalidad VARCHAR(30), precio DECIMAL(12,2))");
            jdbc.update("INSERT INTO servicios VALUES ('CN001', 'Primera consulta', 'Consulta', 'Presencial', 35000)");
            jdbc.update("INSERT INTO citas VALUES ('CN001')");
            var directorio = new DirectorioInicial();
            directorio.actualizarCitas(jdbc);
            jdbc.update("UPDATE servicios SET modalidad = 'Online', precio = 123");
            directorio.actualizarCitas(jdbc);
            assertEquals(0L, jdbc.queryForObject("SELECT version FROM citas", Long.class));
            assertEquals("Presencial", jdbc.queryForObject("SELECT servicio_modalidad FROM citas", String.class));
            assertEquals(new BigDecimal("35000.00"), jdbc.queryForObject("SELECT servicio_precio FROM citas", BigDecimal.class));
        } finally {
            base.shutdown();
        }
    }
}
