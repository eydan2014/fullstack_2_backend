package cl.nutrivida.service;

import cl.nutrivida.dto.DatosAgenda.*;
import cl.nutrivida.dto.UsuarioRespuesta;
import cl.nutrivida.interno.CuentasRemotas;
import cl.nutrivida.interno.EnlaceInterno.Cuenta;
import cl.nutrivida.interno.EnlaceInterno;
import cl.nutrivida.interno.ProfesionalOficial;
import cl.nutrivida.model.Servicio;
import cl.nutrivida.repository.AgendaRepository;
import cl.nutrivida.repository.ServicioRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AgendaService {
    private static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final Set<String> CERRADAS = Set.of("ATENDIDA", "CANCELADA", "INASISTENCIA");
    private static final Set<String> LIBERADAS = Set.of("CANCELADA", "INASISTENCIA");
    private final AgendaRepository agenda;
    private final CuentasRemotas usuarios;
    private final RestClient acceso;
    private final ServicioRepository servicios;

    public AgendaService(AgendaRepository agenda, ServicioRepository servicios,
                         @Value("${nutrivida.acceso.url}") String url,
                         @Value("${nutrivida.interno.clave}") String clave) {
        this.agenda = agenda;
        this.acceso = EnlaceInterno.cliente(url, clave);
        this.usuarios = new CuentasRemotas(acceso);
        this.servicios = servicios;
    }

    @Transactional
    public void prepararDirectorio() {
        agenda.bloquear();
        for (ProfesionalOficial profesional : ProfesionalOficial.EQUIPO) {
            if (agenda.tieneFicha(profesional.id())) continue;
            agenda.guardarFicha(profesional.id(), new Ficha(profesional.especialidad(), ""));
            if (agenda.horarios(profesional.id()).isEmpty()) {
                agenda.guardarHorarios(profesional.id(), profesional.dias().stream()
                        .map(dia -> new Horario(dia, profesional.inicio(), profesional.fin())).toList());
            }
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UsuarioRespuesta estadoProfesional(String id, String actor, boolean activo) {
        agenda.bloquear();
        if (!activo && agenda.tieneCitasActivas(id)) {
            throw error(HttpStatus.CONFLICT, "Resuelve las citas activas antes de desactivar al nutricionista.");
        }
        try {
            return acceso.post().uri(uri -> uri.path("/interno/profesionales/{id}/estado").queryParam("actor", actor).build(id))
                    .body(Map.of("activo", activo)).retrieve().body(UsuarioRespuesta.class);
        } catch (RestClientException error) {
            throw EnlaceInterno.error(error);
        }
    }

    public List<Profesional> profesionales() {
        return usuarios.listar().stream()
                .filter(usuario -> usuario.activo() && usuario.rol().equals("NUTRICIONISTA"))
                .map(usuario -> new Profesional(usuario.id(), usuario.nombre(), agenda.ficha(usuario.id()),
                        agenda.horarios(usuario.id())))
                .toList();
    }

    @Transactional
    public void ficha(String id, Ficha ficha) {
        agenda.bloquear();
        exigirUsuario(usuarios.listar(), id, "NUTRICIONISTA");
        agenda.guardarFicha(id, ficha);
    }

    @Transactional
    public void horarios(String id, List<Horario> horarios) {
        agenda.bloquear();
        exigirUsuario(usuarios.listar(), id, "NUTRICIONISTA");
        if (horarios.stream().anyMatch(h -> !h.inicio().isBefore(h.fin()) || !intervalo(h.inicio()) || !intervalo(h.fin()))
                || horarios.stream().map(Horario::dia).distinct().count() != horarios.size()) {
            throw error(HttpStatus.BAD_REQUEST, "Usa un horario válido por día, en intervalos de 15 minutos.");
        }
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        boolean dejaCitasFuera = agenda.citas("c.profesional_id = ? AND c.fecha >= ?", id, ahora.toLocalDate())
                .stream().anyMatch(cita -> !CERRADAS.contains(cita.estado())
                        && cita.fecha().atTime(cita.hora()).plusMinutes(cita.duracionMinutos()).isAfter(ahora)
                        && !dentroDelHorario(horarios, cita.fecha(), cita.hora(), cita.duracionMinutos()));
        if (dejaCitasFuera) {
            throw error(HttpStatus.CONFLICT, "Reprograma o cancela las citas que quedarían fuera del nuevo horario.");
        }
        agenda.guardarHorarios(id, horarios);
    }

    public List<LocalTime> disponibilidad(String id, String servicioId, LocalDate fecha, String excluir,
                                          String pacienteId, String actor, String rol) {
        List<Cuenta> cuentas = usuarios.listar();
        exigirUsuario(cuentas, id, "NUTRICIONISTA");
        Servicio servicio = servicioActivo(servicios.findById(servicioId));
        Cita anterior = excluir == null ? null : citaVisible(excluir, actor, rol);
        int duracion = duracionReserva(anterior, servicio);
        String paciente = switch (rol) {
            case "PACIENTE" -> actor;
            case "ADMINISTRADOR", "SECRETARIA" -> anterior == null ? pacienteId : anterior.pacienteId();
            default -> null;
        };
        if (paciente != null) exigirUsuario(cuentas, paciente, "PACIENTE");
        List<Cita> citas = citasEnFecha(fecha, id, paciente);
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        return agenda.horarios(id).stream()
                .filter(h -> h.dia() == fecha.getDayOfWeek().getValue())
                .flatMap(h -> IntStream.range(0, (h.fin().toSecondOfDay() - h.inicio().toSecondOfDay()) / 900)
                        .mapToObj(indice -> h.inicio().plusMinutes(indice * 15L))
                        .filter(hora -> hora.toSecondOfDay() + duracion * 60
                                <= h.fin().toSecondOfDay()))
                .filter(hora -> fecha.atTime(hora).isAfter(ahora))
                .filter(hora -> !solapada(citas, excluir, fecha.atTime(hora), fecha.atTime(hora).plusMinutes(duracion)))
                .toList();
    }

    public List<Paciente> pacientes(String actor, String rol) {
        List<String> asignados = rol.equals("NUTRICIONISTA") ? agenda.pacientesAsignados(actor) : List.of();
        return usuarios.listar().stream().filter(u -> u.activo() && u.rol().equals("PACIENTE"))
                .filter(u -> !rol.equals("NUTRICIONISTA") || asignados.contains(u.id()))
                .map(u -> new Paciente(u.id(), u.nombre())).toList();
    }

    public List<Cita> citas(String actor, String rol) {
        List<Cita> visibles = switch (rol) {
            case "PACIENTE" -> agenda.citas("c.paciente_id = ?", actor);
            case "NUTRICIONISTA" -> agenda.citas("c.profesional_id = ?", actor);
            default -> agenda.citas("1 = 1");
        };
        if (visibles.isEmpty()) return visibles;
        Map<String, String> nombres = usuarios.listar().stream().collect(Collectors.toMap(Cuenta::id, Cuenta::nombre));
        return visibles.stream().map(cita -> cita.conNombres(nombres.get(cita.pacienteId()),
                nombres.get(cita.profesionalId()))).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Cita guardar(String id, String actor, String rol, Solicitud datos) {
        agenda.bloquear();
        Cita anterior = id == null ? null : citaVisible(id, actor, rol);
        String paciente = rol.equals("PACIENTE") ? actor : datos.pacienteId();
        if (anterior != null) {
            comprobarAbierta(anterior, datos.version());
            if (datos.pacienteId() != null && !anterior.pacienteId().equals(datos.pacienteId())) {
                throw error(HttpStatus.CONFLICT, "No se puede cambiar el paciente al reprogramar una cita.");
            }
            paciente = anterior.pacienteId();
        }
        if (paciente == null || paciente.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "Selecciona un paciente.");
        }
        Servicio servicio = servicioActivo(servicios.bloquear(datos.servicioId()));
        List<Cuenta> cuentas = usuarios.listar();
        Cuenta usuarioPaciente = exigirUsuario(cuentas, paciente, "PACIENTE");
        Cuenta profesional = exigirUsuario(cuentas, datos.profesionalId(), "NUTRICIONISTA");
        if (servicio.getId().equals("CN004") && !agenda.tieneAtencionPresencial(paciente)) {
            throw error(HttpStatus.BAD_REQUEST, "La teleconsulta requiere una consulta presencial previa atendida.");
        }

        String motivo = datos.motivo().strip();
        if (motivo.length() < 5) {
            throw error(HttpStatus.BAD_REQUEST, "Escribe un motivo de al menos 5 caracteres.");
        }
        int duracion = duracionReserva(anterior, servicio);
        LocalDateTime inicio = datos.fecha().atTime(datos.hora());
        LocalDateTime fin = inicio.plusMinutes(duracion);
        if (!inicio.isAfter(LocalDateTime.now(ZONA)) || !intervalo(datos.hora())
                || !dentroDelHorario(agenda.horarios(datos.profesionalId()), datos.fecha(), datos.hora(), duracion)) {
            throw error(HttpStatus.BAD_REQUEST, "La hora debe ser futura y estar dentro del horario del profesional.");
        }
        List<Cita> citas = citasEnFecha(datos.fecha(), datos.profesionalId(), paciente);
        if (solapada(citas, id, inicio, fin)) {
            throw error(HttpStatus.CONFLICT, "El horario se cruza con otra cita.");
        }
        boolean mantieneServicio = anterior != null && anterior.servicioId().equals(servicio.getId());
        Cita cita = new Cita(id == null ? nuevoId() : id, paciente, datos.profesionalId(),
                servicio.getId(), datos.fecha(), datos.hora(), motivo,
                id == null ? "PENDIENTE" : "REPROGRAMACION", duracion,
                mantieneServicio ? anterior.servicioNombre() : servicio.getNombre(),
                mantieneServicio ? anterior.precio() : servicio.getPrecio(),
                mantieneServicio ? anterior.servicioTipo() : servicio.getTipo(),
                mantieneServicio ? anterior.servicioModalidad() : servicio.getModalidad(),
                anterior == null ? 0 : anterior.version() + 1, usuarioPaciente.nombre(), profesional.nombre());
        if (anterior == null) {
            agenda.crearCita(cita);
        } else if (!agenda.reprogramar(cita, anterior.version())) {
            throw citaDesactualizada();
        }
        return cita;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void estado(String id, String actor, String rol, String estado, long version) {
        agenda.bloquear();
        Cita vigente = citaVisible(id, actor, rol);
        comprobarAbierta(vigente, version);
        if (rol.equals("PACIENTE") && !estado.equals("CANCELADA")) {
            throw error(HttpStatus.FORBIDDEN, "Solo puedes cancelar tus propias citas.");
        }
        if (Set.of("ATENDIDA", "INASISTENCIA").contains(estado)
                && vigente.fecha().atTime(vigente.hora()).isAfter(LocalDateTime.now(ZONA))) {
            throw error(HttpStatus.BAD_REQUEST, "No puedes cerrar una atención futura.");
        }
        if (!agenda.estado(id, estado, version)) throw citaDesactualizada();
    }

    public boolean tieneCitasActivasPaciente(String id) {
        return agenda.tieneCitasActivasPaciente(id);
    }

    public boolean asignado(String profesional, String paciente) {
        return agenda.asignado(profesional, paciente);
    }

    private Cita citaVisible(String id, String actor, String rol) {
        return agenda.citas("c.id = ?", id).stream()
                .filter(cita -> !rol.equals("PACIENTE") || cita.pacienteId().equals(actor))
                .filter(cita -> !rol.equals("NUTRICIONISTA") || cita.profesionalId().equals(actor))
                .findFirst().orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Cita no encontrada."));
    }

    private void comprobarAbierta(Cita cita, Long version) {
        if (version == null) {
            throw error(HttpStatus.BAD_REQUEST, "Indica la versión de la cita.");
        }
        if (CERRADAS.contains(cita.estado()) || cita.version() != version) throw citaDesactualizada();
    }

    private ResponseStatusException citaDesactualizada() {
        return error(HttpStatus.CONFLICT, "La cita cambió o ya está cerrada. Actualiza la agenda antes de continuar.");
    }

    private Cuenta exigirUsuario(List<Cuenta> cuentas, String id, String rol) {
        return cuentas.stream().filter(u -> u.id().equals(id) && u.activo() && u.rol().equals(rol))
                .findFirst().orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "Selecciona una cuenta activa con el rol requerido."));
    }

    private List<Cita> citasEnFecha(LocalDate fecha, String profesionalId, String pacienteId) {
        return agenda.citas("c.fecha = ? AND (c.profesional_id = ? OR c.paciente_id = ?)",
                fecha, profesionalId, pacienteId);
    }

    private int duracionReserva(Cita anterior, Servicio servicio) {
        return anterior != null && anterior.servicioId().equals(servicio.getId())
                ? anterior.duracionMinutos() : servicio.getDuracionMinutos();
    }

    private boolean dentroDelHorario(List<Horario> horarios, LocalDate fecha, LocalTime hora, int duracion) {
        return horarios.stream().anyMatch(h -> h.dia() == fecha.getDayOfWeek().getValue()
                && !hora.isBefore(h.inicio()) && hora.toSecondOfDay() + duracion * 60 <= h.fin().toSecondOfDay());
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
