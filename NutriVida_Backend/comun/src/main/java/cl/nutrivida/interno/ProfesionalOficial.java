package cl.nutrivida.interno;

import java.time.LocalTime;
import java.util.List;

public record ProfesionalOficial(String id, String nombre, String especialidad, List<Integer> dias,
                                 LocalTime inicio, LocalTime fin) {
    public static final List<ProfesionalOficial> EQUIPO = List.of(
            new ProfesionalOficial("NUT001", "Nut. Carolina Fuentes M.", "Obesidad y síndrome metabólico",
                    List.of(1, 3, 5), LocalTime.of(9, 0), LocalTime.of(17, 0)),
            new ProfesionalOficial("NUT002", "Nut. Rodrigo Sepulveda A.", "Nutrición deportiva y rendimiento",
                    List.of(2, 4, 6), LocalTime.of(9, 0), LocalTime.of(14, 0)),
            new ProfesionalOficial("NUT003", "Nut. Daniela Morales C.", "Alimentación vegetariana, vegana y trastornos alimentarios",
                    List.of(1, 2, 3, 4, 5), LocalTime.of(8, 0), LocalTime.of(13, 0)),
            new ProfesionalOficial("NUT004", "Nut. Felipe Araya R.", "Nutrición pediátrica y familiar",
                    List.of(2, 3, 4, 5), LocalTime.of(14, 0), LocalTime.of(19, 0))
    );
}
