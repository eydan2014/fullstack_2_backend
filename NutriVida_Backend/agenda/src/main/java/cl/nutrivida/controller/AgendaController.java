package cl.nutrivida.controller;

import cl.nutrivida.dto.DatosAgenda.*;
import cl.nutrivida.dto.DatosUsuario;
import cl.nutrivida.dto.UsuarioRespuesta;
import cl.nutrivida.service.AgendaService;
import cl.nutrivida.interno.EnlaceInterno;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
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
    private final RestClient acceso;

    public AgendaController(AgendaService agenda, @Value("${nutrivida.acceso.url}") String url,
                            @Value("${nutrivida.interno.clave}") String clave) {
        this.agenda = agenda;
        this.acceso = EnlaceInterno.cliente(url, clave);
    }

    @GetMapping("/profesionales")
    public List<Profesional> profesionales() {
        return agenda.profesionales();
    }

    @PostMapping("/profesionales")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioRespuesta crearProfesional(JwtAuthenticationToken token, @Valid @RequestBody DatosUsuario datos) {
        try {
            return acceso.post().uri(uri -> uri.path("/interno/profesionales").queryParam("actor", token.getName()).build())
                    .body(datos).retrieve().body(UsuarioRespuesta.class);
        } catch (RestClientException error) {
            throw EnlaceInterno.error(error);
        }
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

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail error(ResponseStatusException error) {
        return error.getBody();
    }

    private String rol(JwtAuthenticationToken token) {
        return token.getToken().getClaimAsString("rol");
    }
}
