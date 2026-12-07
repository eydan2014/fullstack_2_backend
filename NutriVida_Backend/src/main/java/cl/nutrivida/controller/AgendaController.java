package cl.nutrivida.controller;

import cl.nutrivida.dto.DatosAgenda.*;
import cl.nutrivida.dto.DatosUsuario;
import cl.nutrivida.dto.UsuarioRespuesta;
import cl.nutrivida.service.AgendaService;
import cl.nutrivida.service.UsuarioService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "jwt")
public class AgendaController {
    private final AgendaService agenda;
    private final UsuarioService usuarios;

    public AgendaController(AgendaService agenda, UsuarioService usuarios) {
        this.agenda = agenda;
        this.usuarios = usuarios;
    }

    @GetMapping("/profesionales")
    public List<Profesional> profesionales() {
        return agenda.profesionales();
    }

    @PostMapping("/profesionales")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioRespuesta crearProfesional(JwtAuthenticationToken token, @Valid @RequestBody DatosUsuario datos) {
        return usuarios.crearProfesional(token.getName(), datos);
    }

    @GetMapping("/profesionales/{id}/disponibilidad")
    public List<LocalTime> disponibilidad(@PathVariable String id, @RequestParam String servicioId,
                                          @RequestParam LocalDate fecha, @RequestParam(required = false) String citaId,
                                          JwtAuthenticationToken token) {
        return agenda.disponibilidad(id, servicioId, fecha, citaId, token.getName(), rol(token));
    }

    @PutMapping("/profesionales/{id}/ficha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ficha(@PathVariable String id, @Valid @RequestBody Ficha datos) {
        agenda.ficha(id, datos);
    }

    @PutMapping("/profesionales/{id}/horarios")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void horarios(@PathVariable String id, @Valid @RequestBody Horarios datos) {
        agenda.horarios(id, datos.horarios());
    }

    @GetMapping("/agenda/pacientes")
    public List<Paciente> pacientes(JwtAuthenticationToken token) {
        return agenda.pacientes(token.getName(), rol(token));
    }

    @GetMapping("/citas")
    public List<Cita> citas(JwtAuthenticationToken token) {
        return agenda.citas(token.getName(), rol(token));
    }

    @PostMapping("/citas")
    @ResponseStatus(HttpStatus.CREATED)
    public Cita solicitar(JwtAuthenticationToken token, @Valid @RequestBody Solicitud datos) {
        return agenda.guardar(null, token.getName(), rol(token), datos);
    }

    @PutMapping("/citas/{id}")
    public Cita reprogramar(@PathVariable String id, JwtAuthenticationToken token, @Valid @RequestBody Solicitud datos) {
        return agenda.guardar(id, token.getName(), rol(token), datos);
    }

    @PatchMapping("/citas/{id}/estado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void estado(@PathVariable String id, JwtAuthenticationToken token, @Valid @RequestBody Estado datos) {
        agenda.estado(id, token.getName(), rol(token), datos.estado());
    }

    @GetMapping("/historial")
    public Historial historial(JwtAuthenticationToken token) {
        return agenda.historial(token.getName(), rol(token));
    }

    @PostMapping("/historial/mediciones")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void medicion(JwtAuthenticationToken token, @Valid @RequestBody MedicionDatos datos) {
        agenda.medicion(null, token.getName(), rol(token), datos);
    }

    @PutMapping("/historial/mediciones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editarMedicion(@PathVariable String id, JwtAuthenticationToken token, @Valid @RequestBody MedicionDatos datos) {
        agenda.medicion(id, token.getName(), rol(token), datos);
    }

    @PostMapping("/historial/planes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void plan(JwtAuthenticationToken token, @Valid @RequestBody PlanDatos datos) {
        agenda.plan(token.getName(), rol(token), datos);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail error(ResponseStatusException error) {
        return error.getBody();
    }

    private String rol(JwtAuthenticationToken token) {
        return token.getToken().getClaimAsString("rol");
    }
}
