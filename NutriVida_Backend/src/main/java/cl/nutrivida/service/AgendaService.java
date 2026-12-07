package cl.nutrivida.service;

import cl.nutrivida.dto.DatosAgenda.*;
import cl.nutrivida.model.Servicio;
import cl.nutrivida.model.Usuario;
import cl.nutrivida.repository.AgendaRepository;
import cl.nutrivida.repository.ServicioRepository;
import cl.nutrivida.repository.UsuarioRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AgendaService {
    private static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final Set<String> CERRADAS = Set.of("ATENDIDA", "CANCELADA", "INASISTENCIA");
    private static final Set<String> LIBERADAS = Set.of("CANCELADA", "INASISTENCIA");
    private final AgendaRepository agenda;
    private final UsuarioRepository usuarios;
    private final ServicioRepository servicios;

    public AgendaService(AgendaRepository agenda, UsuarioRepository usuarios, ServicioRepository servicios) {
        this.agenda = agenda;
        this.usuarios = usuarios;
        this.servicios = servicios;
    }

    public List<Profesional> profesionales() {
        return usuarios.findAllByOrderByNombreAscCorreoAsc().stream()
                .filter(usuario -> usuario.isActivo() && usuario.getRol().equals("NUTRICIONISTA"))
                .map(usuario -> new Profesional(usuario.getId(), usuario.getNombre(), agenda.ficha(usuario.getId()),
                        agenda.horarios(usuario.getId())))
                .toList();
    }

    @Transactional
    public void ficha(String id, Ficha ficha) {
        exigirUsuario(usuarios.bloquearPorIds(List.of(id)), id, "NUTRICIONISTA");
        agenda.guardarFicha(id, ficha);
    }

    @Transactional
    public void horarios(String id, List<Horario> horarios) {
        exigirUsuario(usuarios.bloquearPorIds(List.of(id)), id, "NUTRICIONISTA");
        if (horarios.stream().anyMatch(h -> !h.inicio().isBefore(h.fin()) || !intervalo(h.inicio()) || !intervalo(h.fin()))
                || horarios.stream().map(Horario::dia).distinct().count() != horarios.size()) {
            throw error(HttpStatus.BAD_REQUEST, "Usa un horario válido por día, en intervalos de 15 minutos.");
        }
        agenda.guardarHorarios(id, horarios);
    }

    public List<LocalTime> disponibilidad(String id, String servicioId, LocalDate fecha, String excluir,
                                          String actor, String rol) {
        exigirUsuario(usuarios.findById(id).stream().toList(), id, "NUTRICIONISTA");
        Servicio servicio = servicioActivo(servicios.findById(servicioId));
        String citaExcluida = excluir == null ? null : citaVisible(excluir, actor, rol).id();
        List<Cita> citas = rol.equals("PACIENTE")
                ? agenda.citas("c.fecha = ? AND (c.profesional_id = ? OR c.paciente_id = ?)", fecha, id, actor)
                : agenda.citas("c.fecha = ? AND c.profesional_id = ?", fecha, id);
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        return agenda.horarios(id).stream()
                .filter(h -> h.dia() == fecha.getDayOfWeek().getValue())
                .flatMap(h -> IntStream.range(0, (h.fin().toSecondOfDay() - h.inicio().toSecondOfDay()) / 900)
                        .mapToObj(indice -> h.inicio().plusMinutes(indice * 15L))
                        .filter(hora -> hora.toSecondOfDay() + servicio.getDuracionMinutos() * 60
                                <= h.fin().toSecondOfDay()))
                .filter(hora -> fecha.atTime(hora).isAfter(ahora))
                .filter(hora -> !solapada(citas, citaExcluida, fecha.atTime(hora),
                        fecha.atTime(hora).plusMinutes(servicio.getDuracionMinutos())))
                .toList();
    }

    public List<Paciente> pacientes(String actor, String rol) {
        return agenda.pacientes(rol.equals("NUTRICIONISTA") ? actor : null);
    }

    public List<Cita> citas(String actor, String rol) {
        return switch (rol) {
            case "PACIENTE" -> agenda.citas("c.paciente_id = ?", actor);
            case "NUTRICIONISTA" -> agenda.citas("c.profesional_id = ?", actor);
            default -> agenda.citas("1 = 1");
        };
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Cita guardar(String id, String actor, String rol, Solicitud datos) {
        String paciente = rol.equals("PACIENTE") ? actor : datos.pacienteId();
        if (paciente == null || paciente.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "Selecciona un paciente.");
        }
        Servicio servicio = servicioActivo(servicios.bloquear(datos.servicioId()));
        Cita anterior = id == null ? null : citaVisible(id, actor, rol);
        List<String> ids = Stream.of(paciente, datos.profesionalId(),
                        anterior == null ? null : anterior.pacienteId(), anterior == null ? null : anterior.profesionalId())
                .filter(Objects::nonNull).distinct().sorted().toList();
        List<Usuario> bloqueados = usuarios.bloquearPorIds(ids);
        if (anterior != null) comprobarVigente(anterior, citaVisible(id, actor, rol));
        exigirUsuario(bloqueados, paciente, "PACIENTE");
        exigirUsuario(bloqueados, datos.profesionalId(), "NUTRICIONISTA");
        if (servicio.getId().equals("CN004") && !agenda.tieneAtencionPresencial(paciente)) {
            throw error(HttpStatus.BAD_REQUEST, "La teleconsulta requiere una consulta presencial previa atendida.");
        }

        String motivo = datos.motivo().strip();
        if (motivo.length() < 5) {
            throw error(HttpStatus.BAD_REQUEST, "Escribe un motivo de al menos 5 caracteres.");
        }
        LocalDateTime inicio = datos.fecha().atTime(datos.hora());
        LocalDateTime fin = inicio.plusMinutes(servicio.getDuracionMinutos());
        if (!inicio.isAfter(LocalDateTime.now(ZONA)) || !intervalo(datos.hora()) || !fin.toLocalDate().equals(datos.fecha())
                || agenda.horarios(datos.profesionalId()).stream().noneMatch(h ->
                    h.dia() == datos.fecha().getDayOfWeek().getValue()
                    && !datos.hora().isBefore(h.inicio()) && !fin.toLocalTime().isAfter(h.fin()))) {
            throw error(HttpStatus.BAD_REQUEST, "La hora debe ser futura y estar dentro del horario del profesional.");
        }
        List<Cita> citas = agenda.citas("c.fecha = ? AND (c.profesional_id = ? OR c.paciente_id = ?)",
                datos.fecha(), datos.profesionalId(), paciente);
        if (solapada(citas, id, inicio, fin)) {
            throw error(HttpStatus.CONFLICT, "El horario se cruza con otra cita.");
        }
        Cita cita = new Cita(id == null ? nuevoId() : id, paciente, datos.profesionalId(),
                servicio.getId(), datos.fecha(), datos.hora(), motivo,
                id == null ? "PENDIENTE" : "REPROGRAMACION", servicio.getDuracionMinutos(),
                servicio.getNombre(), servicio.getPrecio());
        agenda.guardarCita(cita, id == null);
        return cita;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void estado(String id, String actor, String rol, String estado) {
        Cita anterior = citaVisible(id, actor, rol);
        usuarios.bloquearPorIds(Stream.of(anterior.pacienteId(), anterior.profesionalId()).distinct().sorted().toList());
        Cita vigente = citaVisible(id, actor, rol);
        comprobarVigente(anterior, vigente);
        if (rol.equals("PACIENTE") && !estado.equals("CANCELADA")) {
            throw error(HttpStatus.FORBIDDEN, "Solo puedes cancelar tus propias citas.");
        }
        if (Set.of("ATENDIDA", "INASISTENCIA").contains(estado)
                && vigente.fecha().atTime(vigente.hora()).isAfter(LocalDateTime.now(ZONA))) {
            throw error(HttpStatus.BAD_REQUEST, "No puedes cerrar una atención futura.");
        }
        agenda.estado(id, estado);
    }

    public Historial historial(String actor, String rol) {
        return switch (rol) {
            case "PACIENTE" -> new Historial(agenda.mediciones("paciente_id = ?", actor), agenda.planes("paciente_id = ?", actor));
            case "NUTRICIONISTA" -> new Historial(agenda.mediciones("profesional_id = ?", actor), agenda.planes("profesional_id = ?", actor));
            default -> new Historial(agenda.mediciones("1 = 1"), agenda.planes("1 = 1"));
        };
    }

    @Transactional
    public void medicion(String id, String actor, String rol, MedicionDatos datos) {
        exigirPacienteAsignado(datos.pacienteId(), actor, rol);
        if (datos.fecha().isAfter(LocalDate.now(ZONA))) {
            throw error(HttpStatus.BAD_REQUEST, "La fecha de medición no puede ser futura.");
        }
        if (agenda.guardarMedicion(id == null ? nuevoId() : id, actor, datos, id == null, rol.equals("ADMINISTRADOR")) == 0) {
            throw error(HttpStatus.NOT_FOUND, "Medición no encontrada.");
        }
    }

    @Transactional
    public void plan(String actor, String rol, PlanDatos datos) {
        exigirPacienteAsignado(datos.pacienteId(), actor, rol);
        String contenido = datos.contenido().strip();
        if (contenido.length() < 10) {
            throw error(HttpStatus.BAD_REQUEST, "El plan debe tener al menos 10 caracteres.");
        }
        agenda.crearPlan(new Plan(nuevoId(), datos.pacienteId(), actor, LocalDate.now(ZONA), contenido));
    }

    private void exigirPacienteAsignado(String id, String actor, String rol) {
        exigirUsuario(usuarios.bloquearPorIds(List.of(id)), id, "PACIENTE");
        if (rol.equals("NUTRICIONISTA") && agenda.citas(
                "c.paciente_id = ? AND c.profesional_id = ? AND c.estado <> 'CANCELADA'", id, actor).isEmpty()) {
            throw error(HttpStatus.FORBIDDEN, "El paciente no está asignado a este profesional.");
        }
    }

    private Cita citaVisible(String id, String actor, String rol) {
        return agenda.citas("c.id = ?", id).stream()
                .filter(cita -> !rol.equals("PACIENTE") || cita.pacienteId().equals(actor))
                .filter(cita -> !rol.equals("NUTRICIONISTA") || cita.profesionalId().equals(actor))
                .findFirst().orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Cita no encontrada."));
    }

    private void comprobarVigente(Cita anterior, Cita vigente) {
        if (!anterior.equals(vigente) || CERRADAS.contains(vigente.estado())) {
            throw error(HttpStatus.CONFLICT, "La cita cambió o ya está cerrada.");
        }
    }

    private void exigirUsuario(List<Usuario> cuentas, String id, String rol) {
        if (cuentas.stream().noneMatch(u -> u.getId().equals(id) && u.isActivo() && u.getRol().equals(rol))) {
            throw error(HttpStatus.BAD_REQUEST, "Selecciona una cuenta activa con el rol requerido.");
        }
    }

    private Servicio servicioActivo(java.util.Optional<Servicio> servicio) {
        return servicio.filter(Servicio::isActivo)
                .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "Selecciona un servicio activo."));
    }

    private boolean solapada(List<Cita> citas, String excluir, LocalDateTime inicio, LocalDateTime fin) {
        return citas.stream().filter(cita -> !cita.id().equals(excluir) && !LIBERADAS.contains(cita.estado()))
                .anyMatch(cita -> cita.fecha().atTime(cita.hora()).isBefore(fin)
                        && inicio.isBefore(cita.fecha().atTime(cita.hora()).plusMinutes(cita.duracionMinutos())));
    }

    private static boolean intervalo(LocalTime hora) {
        return hora.getMinute() % 15 == 0 && hora.getSecond() == 0 && hora.getNano() == 0;
    }

    private static String nuevoId() {
        return UUID.randomUUID().toString();
    }

    private static ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
