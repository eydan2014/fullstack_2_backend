package cl.nutrivida.service;

import cl.nutrivida.dto.DatosUsuario;
import cl.nutrivida.dto.LoginSolicitud;
import cl.nutrivida.dto.RegistroPaciente;
import cl.nutrivida.model.Rol;
import cl.nutrivida.model.Usuario;
import cl.nutrivida.repository.SesionRepository;
import cl.nutrivida.repository.UsuarioRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UsuarioServiceTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final SesionRepository sesiones = mock(SesionRepository.class);
    private final AgendaUsuarios agenda = mock(AgendaUsuarios.class);
    private final UsuarioService servicio = new UsuarioService(usuarios, sesiones, mock(PasswordEncoder.class),
            mock(Validator.class), agenda);
    private final Usuario paciente = cuenta("paciente", Rol.PACIENTE);
    private final Usuario administrador = cuenta("admin", Rol.ADMINISTRADOR);

    private Usuario cuenta(String id, Rol rol) {
        Usuario usuario = new Usuario(id, id + "@nutrivida.example", null, null, null, rol);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    @Test
    void rechazaDesactivacionYCambioDeRolConCitasAbiertas() {
        when(usuarios.bloquearPorIds(List.of("admin", "paciente"))).thenReturn(List.of(administrador, paciente));
        when(agenda.tieneCitasActivas("paciente")).thenReturn(true);
        DatosUsuario edicion = new DatosUsuario("Paciente", paciente.getCorreo(), null, null, null, Rol.SECRETARIA);

        var baja = assertThrows(ResponseStatusException.class, () -> servicio.cambiarEstado("admin", "paciente", false));
        var cambio = assertThrows(ResponseStatusException.class, () -> servicio.editar("admin", "paciente", edicion));

        assertEquals(HttpStatus.CONFLICT, baja.getStatusCode());
        assertEquals(HttpStatus.CONFLICT, cambio.getStatusCode());
        assertTrue(paciente.isActivo());
        assertEquals("PACIENTE", paciente.getRol());
        verifyNoInteractions(sesiones);
    }

    @Test
    void permiteDesactivarSinCitasActivas() {
        when(usuarios.bloquearPorIds(List.of("admin", "paciente"))).thenReturn(List.of(administrador, paciente));
        when(agenda.tieneCitasActivas("paciente")).thenReturn(false);

        assertFalse(servicio.cambiarEstado("admin", "paciente", false).activo());
        verify(agenda).tieneCitasActivas("paciente");
        verify(sesiones).revocarDeUsuario("paciente");
    }

    @Test
    void identificaElCorreoDuplicadoAlCrearProfesional() {
        when(usuarios.bloquearPorIds(List.of("admin", "admin"))).thenReturn(List.of(administrador));
        when(usuarios.findByCorreo(paciente.getCorreo())).thenReturn(Optional.of(paciente));
        DatosUsuario datos = new DatosUsuario("Otra cuenta", paciente.getCorreo(), null, null, null, Rol.NUTRICIONISTA);

        var error = assertThrows(ResponseStatusException.class, () -> servicio.crearProfesional("admin", datos));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(Map.of("correo", "El correo ya está registrado."), error.getBody().getProperties().get("errores"));
    }

    @Test
    void identificaElRutDuplicadoDespuesDeNormalizarlo() {
        when(usuarios.findByRut("1234567-4")).thenReturn(Optional.of(paciente));
        RegistroPaciente datos = new RegistroPaciente("Prueba", "otro@nutrivida.example", "01.234.567-4", "912345678", null);

        var error = assertThrows(ResponseStatusException.class, () -> servicio.registrar(datos));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(Map.of("rut", "El RUT ya está registrado."), error.getBody().getProperties().get("errores"));
    }

    @Test
    void cambiarCorreoNoPermiteReutilizarElDeOtraCuenta() {
        when(usuarios.bloquearPorIds(List.of("admin", "paciente"))).thenReturn(List.of(administrador, paciente));
        when(usuarios.findByCorreo(administrador.getCorreo())).thenReturn(Optional.of(administrador));
        DatosUsuario edicion = new DatosUsuario("Paciente", administrador.getCorreo(), "12.345.678-5",
                "912345678", null, Rol.PACIENTE);

        var error = assertThrows(ResponseStatusException.class, () -> servicio.editar("admin", "paciente", edicion));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(Map.of("correo", "El correo ya está registrado."), error.getBody().getProperties().get("errores"));
        assertEquals("paciente@nutrivida.example", paciente.getCorreo());
        verifyNoInteractions(agenda, sesiones);
    }

    @Test
    void validaCamposVaciosAlIniciarSesion() {
        try (var validadores = Validation.buildDefaultValidatorFactory()) {
            var errores = validadores.getValidator().validate(new LoginSolicitud(" ", ""));
            assertEquals(Set.of("Ingresa el correo.", "Ingresa la clave."),
                    errores.stream().map(error -> error.getMessage()).collect(Collectors.toSet()));
        }
    }
}
