package cl.nutrivida.interno;

import cl.nutrivida.interno.EnlaceInterno.Identidad;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public final class AutenticacionRemota {
    private static final Set<String> ROLES = Set.of("ADMINISTRADOR", "SECRETARIA", "NUTRICIONISTA", "PACIENTE");

    private AutenticacionRemota() {}

    public static JwtDecoder decodificador(RestClient acceso) {
        return token -> {
            Identidad identidad;
            try {
                identidad = acceso.get().uri("/interno/sesion")
                        .headers(h -> h.setBearerAuth(token)).retrieve().body(Identidad.class);
            } catch (RestClientResponseException error) {
                if (error.getStatusCode().value() == 401 || error.getStatusCode().value() == 403) {
                    throw new BadJwtException("Sesión no válida.", error);
                }
                throw new JwtException("No se pudo comprobar la sesión.", error);
            } catch (RestClientException error) {
                throw new JwtException("No se pudo comprobar la sesión.", error);
            }
            if (identidad == null || identidad.id() == null || identidad.rol() == null || !ROLES.contains(identidad.rol())) {
                throw new BadJwtException("Identidad inválida.");
            }
            return Jwt.withTokenValue(token).header("alg", "HS256").subject(identidad.id())
                    .claim("rol", identidad.rol()).build();
        };
    }

    public static JwtAuthenticationToken autenticar(Jwt jwt) {
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("rol"))));
    }
}
