package cl.nutrivida.config;

import cl.nutrivida.service.AgendaService;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class DirectorioInicial {
    @Bean
    ApplicationRunner prepararDirectorio(AgendaService agenda, JdbcTemplate jdbc) {
        return argumentos -> {
            actualizarCitas(jdbc);
            agenda.prepararDirectorio();
        };
    }

    void actualizarCitas(JdbcTemplate jdbc) {
        Set<String> columnas = jdbc.query("SELECT * FROM citas WHERE 1 = 0", filas -> {
            Set<String> nombres = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            var metadatos = filas.getMetaData();
            for (int i = 1; i <= metadatos.getColumnCount(); i++) nombres.add(metadatos.getColumnName(i));
            return nombres;
        });
        if (!columnas.contains("version")) jdbc.execute("ALTER TABLE citas ADD version BIGINT NOT NULL DEFAULT 0");
        if (!columnas.contains("servicio_nombre")) jdbc.execute("ALTER TABLE citas ADD servicio_nombre VARCHAR(255)");
        if (!columnas.contains("servicio_precio")) jdbc.execute("ALTER TABLE citas ADD servicio_precio DECIMAL(12, 2)");
        if (!columnas.contains("servicio_tipo")) jdbc.execute("ALTER TABLE citas ADD servicio_tipo VARCHAR(255)");
        if (!columnas.contains("servicio_modalidad")) jdbc.execute("ALTER TABLE citas ADD servicio_modalidad VARCHAR(255)");
        jdbc.update("""
                UPDATE citas SET servicio_nombre = (SELECT nombre FROM servicios WHERE id = citas.servicio_id),
                                 servicio_precio = (SELECT precio FROM servicios WHERE id = citas.servicio_id),
                                 servicio_tipo = (SELECT tipo FROM servicios WHERE id = citas.servicio_id),
                                 servicio_modalidad = (SELECT modalidad FROM servicios WHERE id = citas.servicio_id)
                WHERE servicio_nombre IS NULL
                """);
    }
}
