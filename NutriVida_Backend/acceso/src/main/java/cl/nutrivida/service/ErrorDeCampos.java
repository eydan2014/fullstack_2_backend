package cl.nutrivida.service;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ErrorDeCampos extends ResponseStatusException {
    ErrorDeCampos(String campo, String mensaje) {
        this(HttpStatus.BAD_REQUEST, mensaje, Map.of(campo, mensaje));
    }

    ErrorDeCampos(HttpStatus estado, String mensaje, Map<String, String> errores) {
        super(estado, mensaje);
        getBody().setProperty("errores", errores);
    }
}
