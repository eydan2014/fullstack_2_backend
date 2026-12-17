package cl.nutrivida.controller;

import cl.nutrivida.dto.UsuarioRespuesta;
import cl.nutrivida.interno.EnlaceInterno;
import cl.nutrivida.service.AgendaService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@Hidden
@RestController
public class AgendaInternaController {
    private final AgendaService agenda;
    private final String clave;

    public AgendaInternaController(AgendaService agenda, @Value("${nutrivida.interno.clave}") String clave) {
        this.agenda = agenda;
        this.clave = clave;
    }

    @GetMapping("/interno/asignacion")
    public boolean asignado(@RequestParam String profesional, @RequestParam String paciente,
                            @RequestHeader(EnlaceInterno.CABECERA) String acceso) {
        EnlaceInterno.verificar(clave, acceso);
        return agenda.asignado(profesional, paciente);
    }

    @GetMapping("/interno/pacientes/{id}/citas-activas")
    public boolean citasActivas(@PathVariable String id, @RequestHeader(EnlaceInterno.CABECERA) String acceso) {
        EnlaceInterno.verificar(clave, acceso);
        return agenda.tieneCitasActivasPaciente(id);
    }

    @PostMapping("/interno/profesionales/{id}/estado")
    public UsuarioRespuesta estado(@PathVariable String id, @RequestParam String actor,
                                   @RequestHeader(EnlaceInterno.CABECERA) String acceso,
                                   @Valid @RequestBody Estado estado) {
        EnlaceInterno.verificar(clave, acceso);
        return agenda.estadoProfesional(id, actor, estado.activo());
    }

    public record Estado(@NotNull Boolean activo) {}
}
