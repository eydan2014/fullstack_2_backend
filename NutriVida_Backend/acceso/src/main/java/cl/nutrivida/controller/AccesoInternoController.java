package cl.nutrivida.controller;

import cl.nutrivida.dto.DatosUsuario;
import cl.nutrivida.dto.UsuarioRespuesta;
import cl.nutrivida.dto.UsuarioEstado;
import cl.nutrivida.interno.EnlaceInterno;
import cl.nutrivida.interno.EnlaceInterno.Cuenta;
import cl.nutrivida.interno.EnlaceInterno.Identidad;
import cl.nutrivida.service.UsuarioService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@Hidden
@RestController
@RequestMapping("/interno")
public class AccesoInternoController {
    private final UsuarioService usuarios;
    private final String clave;

    public AccesoInternoController(UsuarioService usuarios, @Value("${nutrivida.interno.clave}") String clave) {
        this.usuarios = usuarios;
        this.clave = clave;
    }

    @GetMapping("/sesion")
    public Identidad sesion(JwtAuthenticationToken token, @RequestHeader(EnlaceInterno.CABECERA) String acceso) {
        EnlaceInterno.verificar(clave, acceso);
        return new Identidad(token.getName(), token.getToken().getClaimAsString("rol"));
    }

    @GetMapping("/cuentas")
    public List<Cuenta> cuentas(@RequestHeader(EnlaceInterno.CABECERA) String acceso) {
        EnlaceInterno.verificar(clave, acceso);
        return usuarios.listar().stream().map(u -> new Cuenta(u.id(), u.nombre(), u.rol(), u.activo())).toList();
    }

    @PostMapping("/profesionales")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioRespuesta crear(@RequestHeader(EnlaceInterno.CABECERA) String acceso,
                                  @RequestParam String actor, @Valid @RequestBody DatosUsuario datos) {
        EnlaceInterno.verificar(clave, acceso);
        return usuarios.crearProfesional(actor, datos);
    }
    @PostMapping("/profesionales/{id}/estado")
    public UsuarioRespuesta estado(@PathVariable String id, @RequestParam String actor,
                                   @RequestHeader(EnlaceInterno.CABECERA) String acceso,
                                   @Valid @RequestBody UsuarioEstado estado) {
        EnlaceInterno.verificar(clave, acceso);
        return usuarios.cambiarEstadoProfesional(actor, id, estado.activo());
    }
}
