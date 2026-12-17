package cl.nutrivida.service;

import cl.nutrivida.dto.DatosAgenda.Cita;
import cl.nutrivida.dto.DatosAgenda.Horario;
import cl.nutrivida.dto.DatosAgenda.Solicitud;
import cl.nutrivida.repository.ConsultaCitasRepository;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"nutrivida.interno.clave=clave-interna-solo-para-datos-de-prueba",
        "spring.datasource.url=jdbc:h2:mem:prueba_agenda"})
@Transactional
class AgendaServiceTest {
    private static HttpServer acceso;
    private final LocalDate lunes = LocalDate.now(ZoneId.of("America/Santiago")).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    @Autowired AgendaService agenda;
    @Autowired ConsultaCitasRepository consultas;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void prepararAcceso(DynamicPropertyRegistry propiedades) throws IOException {
        acceso = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        acceso.createContext("/interno/cuentas", peticion -> {
            byte[] cuentas = """
                    [{"id":"A","nombre":"Paciente A","rol":"PACIENTE","activo":true},
                     {"id":"B","nombre":"Paciente B","rol":"PACIENTE","activo":true},
                     {"id":"NUT001","nombre":"Profesional 1","rol":"NUTRICIONISTA","activo":true},
                     {"id":"NUT003","nombre":"Profesional 3","rol":"NUTRICIONISTA","activo":true}]
                    """.getBytes(StandardCharsets.UTF_8);
            peticion.getResponseHeaders().set("Content-Type", "application/json");
            peticion.sendResponseHeaders(200, cuentas.length);
            try (var salida = peticion.getResponseBody()) {
                salida.write(cuentas);
            }
        });
        acceso.start();
        propiedades.add("nutrivida.acceso.url", () -> "http://127.0.0.1:" + acceso.getAddress().getPort());
    }

    @AfterAll
    static void cerrarAcceso() {
        if (acceso != null) acceso.stop(0);
    }

    private Cita guardar(String id, String paciente, String servicio, int hora, Long version) {
        Solicitud datos = new Solicitud(paciente, "NUT001", servicio, lunes, LocalTime.of(hora, 0),
                "Consulta inicial", version);
        return agenda.guardar(id, "ADM", "ADMINISTRADOR", datos);
    }

    private void conflicto(Runnable cambio) {
        var error = assertThrows(ResponseStatusException.class, cambio::run);
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void conservaElPacienteYRechazaCambiosDesactualizados() {
        Cita cita = guardar(null, "A", "CN001", 9, null);
        conflicto(() -> guardar(cita.id(), "B", "CN001", 10, cita.version()));
        Cita nueva = guardar(cita.id(), "A", "CN001", 10, cita.version());
        assertEquals(1, nueva.version());
        conflicto(() -> agenda.estado(cita.id(), "ADM", "ADMINISTRADOR", "CANCELADA", cita.version()));
        conflicto(() -> guardar(cita.id(), "A", "CN001", 11, cita.version()));
        assertEquals(nueva, agenda.citas("A", "PACIENTE").get(0));
        assertTrue(agenda.citas("B", "PACIENTE").isEmpty());
        agenda.estado(cita.id(), "ADM", "ADMINISTRADOR", "CONFIRMADA", nueva.version());
        assertEquals(2, agenda.citas("A", "PACIENTE").get(0).version());
    }

    @Test
    void protegeLaFranjaCompletaYDescuentaReservasConOtrosProfesionales() {
        Cita cita = guardar(null, "A", "CN001", 9, null);
        assertTrue(agenda.tieneCitasActivasPaciente("A"));
        assertTrue(consultas.tieneCitasActivas("CN001"));
        conflicto(() -> agenda.horarios("NUT001", List.of()));
        conflicto(() -> agenda.horarios("NUT001", List.of(new Horario(1, cita.hora(), LocalTime.of(9, 45)))));
        assertFalse(agenda.disponibilidad("NUT003", "CN001", lunes, null, "A", "REC", "SECRETARIA").contains(cita.hora()));
        assertTrue(agenda.disponibilidad("NUT003", "CN001", lunes, null, "B", "REC", "SECRETARIA").contains(cita.hora()));
        agenda.estado(cita.id(), "A", "PACIENTE", "CANCELADA", cita.version());
        assertFalse(agenda.tieneCitasActivasPaciente("A"));
        assertFalse(consultas.tieneCitasActivas("CN001"));
        agenda.horarios("NUT001", List.of());
    }

    @Test
    void conservaLasCondicionesReservadasYExigeUnaConsultaParaTeleatencion() {
        Cita taller = guardar(null, "A", "TG001", 9, null);
        marcarAtendida(taller.id());
        var error = assertThrows(ResponseStatusException.class, () -> guardar(null, "A", "CN004", 11, null));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        Cita consulta = guardar(null, "A", "CN001", 11, null);
        jdbc.update("UPDATE servicios SET nombre = 'Nuevo', precio = 123, modalidad = 'Online' WHERE id = 'CN001'");
        Cita editada = guardar(consulta.id(), "A", "CN001", 12, consulta.version());
        assertEquals(consulta.precio(), editada.precio());
        assertEquals(consulta.servicioNombre(), editada.servicioNombre());
        marcarAtendida(editada.id());
        assertEquals("PENDIENTE", guardar(null, "A", "CN004", 13, null).estado());
    }

    private void marcarAtendida(String id) {
        jdbc.update("UPDATE citas SET fecha = ?, estado = 'ATENDIDA' WHERE id = ?", lunes.minusWeeks(2), id);
    }
}
