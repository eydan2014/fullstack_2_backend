package cl.nutrivida.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class EsquemaHistorial {
    private final JdbcTemplate jdbc;

    public EsquemaHistorial(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    public void preparar() {
        agregarSiFalta("mediciones", "orden_creacion", "BIGINT AUTO_INCREMENT UNIQUE");
        agregarSiFalta("planes_nutricionales", "orden_creacion", "BIGINT AUTO_INCREMENT UNIQUE");
        agregarSiFalta("planes_nutricionales", "profesional_nombre", "VARCHAR(100)");
    }

    private void agregarSiFalta(String tabla, String columna, String tipo) {
        Boolean existe = jdbc.query("SELECT * FROM " + tabla + " WHERE 1 = 0", filas -> {
            var campos = filas.getMetaData();
            for (int i = 1; i <= campos.getColumnCount(); i++) {
                if (columna.equalsIgnoreCase(campos.getColumnName(i))) return true;
            }
            return false;
        });
        if (!Boolean.TRUE.equals(existe)) {
            jdbc.execute("ALTER TABLE " + tabla + " ADD COLUMN " + columna + " " + tipo);
        }
    }
}
