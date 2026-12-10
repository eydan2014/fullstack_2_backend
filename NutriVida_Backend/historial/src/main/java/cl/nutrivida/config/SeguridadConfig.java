package cl.nutrivida.config;

import cl.nutrivida.interno.AutenticacionRemota;
import cl.nutrivida.interno.EnlaceInterno;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SeguridadConfig {
    @Bean
    JwtDecoder jwtDecoder(@Value("${nutrivida.acceso.url}") String url,
                          @Value("${nutrivida.interno.clave}") String clave) {
        return AutenticacionRemota.decodificador(EnlaceInterno.cliente(url, clave));
    }

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rutas -> rutas
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/historial").hasAnyRole("ADMINISTRADOR", "NUTRICIONISTA", "PACIENTE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/historial/mediciones", "/api/v1/historial/planes").hasAnyRole("ADMINISTRADOR", "NUTRICIONISTA")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/historial/mediciones/*").hasAnyRole("ADMINISTRADOR", "NUTRICIONISTA")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(api -> api.jwt(jwt -> jwt.jwtAuthenticationConverter(AutenticacionRemota::autenticar)))
                .build();
    }
}
