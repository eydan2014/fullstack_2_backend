package cl.nutrivida.service;

import cl.nutrivida.dto.UsuarioEstado;
import cl.nutrivida.dto.UsuarioRespuesta;
import cl.nutrivida.interno.EnlaceInterno;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AgendaUsuarios {
    private static final String ERROR_CITAS = "No se pudieron comprobar las citas del paciente.";
    private final RestClient agenda;

    public AgendaUsuarios(@Value("${nutrivida.agenda.url}") String url,
                          @Value("${nutrivida.interno.clave}") String clave) {
        this.agenda = EnlaceInterno.cliente(url, clave);
    }

    public boolean tieneCitasActivas(String pacienteId) {
        try {
            Boolean activas = agenda.get().uri("/interno/pacientes/{id}/citas-activas", pacienteId)
                    .retrieve().body(Boolean.class);
            if (activas != null) return activas;
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ERROR_CITAS, error);
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ERROR_CITAS);
    }

    public UsuarioRespuesta estadoProfesional(String actor, String id, UsuarioEstado estado) {
        try {
            return agenda.post().uri(uri -> uri.path("/interno/profesionales/{id}/estado")
                            .queryParam("actor", actor).build(id))
                    .body(estado).retrieve().body(UsuarioRespuesta.class);
        } catch (RestClientException error) {
            if (error instanceof RestClientResponseException respuesta && respuesta.getStatusCode().value() == 409) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Resuelve las citas activas antes de desactivar al nutricionista.");
            }
            throw EnlaceInterno.error(error);
        }
    }
}
