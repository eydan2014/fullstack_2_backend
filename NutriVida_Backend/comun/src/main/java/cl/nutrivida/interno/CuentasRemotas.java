package cl.nutrivida.interno;

import cl.nutrivida.interno.EnlaceInterno.Cuenta;
import java.util.List;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public final class CuentasRemotas {
    private final RestClient acceso;

    public CuentasRemotas(RestClient acceso) {
        this.acceso = acceso;
    }

    public List<Cuenta> listar() {
        try {
            return List.of(acceso.get().uri("/interno/cuentas").retrieve().body(Cuenta[].class));
        } catch (RestClientException error) {
            throw EnlaceInterno.error(error);
        }
    }
}
