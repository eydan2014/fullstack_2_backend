package cl.nutrivida.controller;

import cl.nutrivida.interno.EnlaceInterno;
import cl.nutrivida.service.AgendaService;
import io.swagger.v3.oas.annotations.Hidden;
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
}
