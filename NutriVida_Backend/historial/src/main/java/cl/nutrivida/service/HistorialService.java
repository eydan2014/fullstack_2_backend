package cl.nutrivida.service;

import cl.nutrivida.dto.DatosAgenda.*;
import cl.nutrivida.interno.CuentasRemotas;
import cl.nutrivida.interno.EnlaceInterno;
import cl.nutrivida.interno.EnlaceInterno.Cuenta;
import cl.nutrivida.repository.HistorialRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class HistorialService {
    private static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private final HistorialRepository historial;
    private final CuentasRemotas cuentas;
    private final RestClient agenda;

    public HistorialService(HistorialRepository historial, @Value("${nutrivida.acceso.url}") String urlAcceso,
                            @Value("${nutrivida.agenda.url}") String urlAgenda,
                            @Value("${nutrivida.interno.clave}") String clave) {
        this.historial = historial;
        this.cuentas = new CuentasRemotas(EnlaceInterno.cliente(urlAcceso, clave));
        this.agenda = EnlaceInterno.cliente(urlAgenda, clave);
    }

    public Historial historial(String actor, String rol) {
        Historial datos = switch (rol) {
            case "PACIENTE" -> new Historial(historial.mediciones("paciente_id = ?", actor), historial.planes("paciente_id = ?", actor));
            case "NUTRICIONISTA" -> new Historial(historial.mediciones("profesional_id = ?", actor), historial.planes("profesional_id = ?", actor));
            default -> new Historial(historial.mediciones("1 = 1"), historial.planes("1 = 1"));
        };
        if (datos.planes().stream().noneMatch(plan -> plan.profesionalNombre() == null)) return datos;
        Map<String, String> autores = cuentas.listar().stream().collect(Collectors.toMap(Cuenta::id, Cuenta::nombre));
        List<Plan> planes = datos.planes().stream()
                .map(plan -> plan.profesionalNombre() != null ? plan :
                        new Plan(plan.id(), plan.pacienteId(), plan.profesionalId(),
                                autores.getOrDefault(plan.profesionalId(), "Autor no disponible"),
                                plan.fecha(), plan.contenido()))
                .toList();
        return new Historial(datos.mediciones(), planes);
    }

    @Transactional
    public void medicion(String id, String actor, String rol, MedicionDatos datos) {
        validarRegistro(datos.pacienteId(), actor, rol);
        if (datos.fecha().isAfter(LocalDate.now(ZONA))) {
            throw campoInvalido("fecha", "La fecha de medición no puede ser futura.");
        }
        if (historial.guardarMedicion(id == null ? UUID.randomUUID().toString() : id, actor, datos, id == null, rol.equals("ADMINISTRADOR")) == 0) {
            throw error(HttpStatus.NOT_FOUND, "Medición no encontrada.");
        }
    }

    @Transactional
    public void plan(String actor, String rol, PlanDatos datos) {
        Cuenta autor = validarRegistro(datos.pacienteId(), actor, rol);
        String contenido = datos.contenido().strip();
        if (contenido.length() < 10) {
            throw campoInvalido("contenido", "El plan debe tener al menos 10 caracteres.");
        }
        historial.crearPlan(new Plan(UUID.randomUUID().toString(), datos.pacienteId(), actor, autor.nombre(),
                LocalDate.now(ZONA), contenido));
    }

    private Cuenta validarRegistro(String id, String actor, String rol) {
        List<Cuenta> directorio = cuentas.listar();
        if (directorio.stream().noneMatch(u -> u.id().equals(id) && u.activo() && u.rol().equals("PACIENTE"))) {
            throw error(HttpStatus.BAD_REQUEST, "Selecciona un paciente activo.");
        }
        if (rol.equals("NUTRICIONISTA") && !asignado(id, actor)) {
            throw error(HttpStatus.FORBIDDEN, "El paciente no está asignado a este profesional.");
        }
        return directorio.stream().filter(u -> u.id().equals(actor) && u.activo() && u.rol().equals(rol))
                .findFirst().orElseThrow(() -> error(HttpStatus.FORBIDDEN, "Selecciona una cuenta activa."));
    }

    private boolean asignado(String paciente, String profesional) {
        try {
            return Boolean.TRUE.equals(agenda.get().uri(uri -> uri.path("/interno/asignacion")
                    .queryParam("paciente", paciente).queryParam("profesional", profesional).build())
                    .retrieve().body(Boolean.class));
        } catch (RestClientException error) {
            throw EnlaceInterno.error(error);
        }
    }

    private static ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }

    private static ResponseStatusException campoInvalido(String campo, String mensaje) {
        ResponseStatusException error = error(HttpStatus.BAD_REQUEST, mensaje);
        error.getBody().setProperty("errores", Map.of(campo, mensaje));
        return error;
    }
}
