package cl.nutrivida.config;

import cl.nutrivida.service.AgendaService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DirectorioInicial {
    @Bean
    ApplicationRunner prepararDirectorio(AgendaService agenda) {
        return argumentos -> agenda.prepararDirectorio();
    }
}
