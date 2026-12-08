package cl.nutrivida.controller;

import cl.nutrivida.dto.DatosAgenda.*;
import cl.nutrivida.service.HistorialService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "jwt")
public class HistorialController {
    private final HistorialService historial;

    public HistorialController(HistorialService historial) {
        this.historial = historial;
    }

    @GetMapping("/historial")
    public Historial historial(JwtAuthenticationToken token) {
        return historial.historial(token.getName(), rol(token));
    }

    @PostMapping("/historial/mediciones")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void medicion(JwtAuthenticationToken token, @Valid @RequestBody MedicionDatos datos) {
        historial.medicion(null, token.getName(), rol(token), datos);
    }

    @PutMapping("/historial/mediciones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editarMedicion(@PathVariable String id, JwtAuthenticationToken token, @Valid @RequestBody MedicionDatos datos) {
        historial.medicion(id, token.getName(), rol(token), datos);
    }

    @PostMapping("/historial/planes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void plan(JwtAuthenticationToken token, @Valid @RequestBody PlanDatos datos) {
        historial.plan(token.getName(), rol(token), datos);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail error(ResponseStatusException error) {
        return error.getBody();
    }

    private String rol(JwtAuthenticationToken token) {
        return token.getToken().getClaimAsString("rol");
    }
}
