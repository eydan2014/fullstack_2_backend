package cl.nutrivida.interno;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

public final class EnlaceInterno {
    public static final String CABECERA = "X-NutriVida-Interno";

    private EnlaceInterno() {}

    public static RestClient cliente(String url, String clave) {
        validarClave(clave);
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(2));
        fabrica.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder().baseUrl(url).requestFactory(fabrica).defaultHeader(CABECERA, clave).build();
    }

    public static void verificar(String esperada, String recibida) {
        validarClave(esperada);
        if (recibida == null || !MessageDigest.isEqual(
                esperada.getBytes(StandardCharsets.UTF_8), recibida.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso interno requerido.");
        }
    }

    public static ResponseStatusException error(RestClientException error) {
        if (error instanceof RestClientResponseException respuesta && respuesta.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(respuesta.getStatusCode(), "El servicio rechazó la operación.");
        }
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio interno no está disponible.");
    }

    private static void validarClave(String clave) {
        if (clave.length() < 32) throw new IllegalArgumentException("NUTRIVIDA_INTERNO_CLAVE requiere al menos 32 caracteres.");
    }

    public record Cuenta(String id, String nombre, String rol, boolean activo) {}
    public record Identidad(String id, String rol) {}
}
