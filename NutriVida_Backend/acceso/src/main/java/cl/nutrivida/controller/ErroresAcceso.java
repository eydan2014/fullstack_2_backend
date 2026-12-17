package cl.nutrivida.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ErroresAcceso {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail datosInvalidos(MethodArgumentNotValidException error) {
        Map<String, String> errores = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors().forEach(campo -> {
            if ("NotBlank".equals(campo.getCode())) {
                errores.put(campo.getField(), campo.getDefaultMessage());
            } else {
                errores.putIfAbsent(campo.getField(), campo.getDefaultMessage());
            }
        });
        ProblemDetail detalle = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Revisa los campos indicados.");
        detalle.setProperty("errores", errores);
        return detalle;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail errorDeAcceso(ResponseStatusException error) {
        return error.getBody();
    }
}
