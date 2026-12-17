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
                        .requestMatchers(HttpMethod.GET, "/api/v1/profesionales", "/api/v1/profesionales/*/disponibilidad", "/api/v1/citas").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/servicios", "/api/v1/servicios/*").authenticated()
                        .requestMatchers(HttpMethod.HEAD, "/api/v1/servicios", "/api/v1/servicios/*").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/servicios", "/api/v1/reportes/atenciones").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/profesionales", "/api/v1/servicios").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/profesionales/*/ficha", "/api/v1/profesionales/*/horarios", "/api/v1/servicios/*").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/servicios/*/estado").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/servicios/*").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/agenda/pacientes").hasAnyRole("ADMINISTRADOR", "SECRETARIA", "NUTRICIONISTA")
                        .requestMatchers(HttpMethod.POST, "/api/v1/citas").hasAnyRole("ADMINISTRADOR", "SECRETARIA", "PACIENTE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/citas/*").hasAnyRole("ADMINISTRADOR", "SECRETARIA", "PACIENTE")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/citas/*/estado").authenticated()
                        .requestMatchers(HttpMethod.GET, "/interno/asignacion", "/interno/pacientes/*/citas-activas").permitAll()
                        .requestMatchers(HttpMethod.POST, "/interno/profesionales/*/estado").permitAll()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(api -> api.jwt(jwt -> jwt.jwtAuthenticationConverter(AutenticacionRemota::autenticar)))
                .build();
    }
}
