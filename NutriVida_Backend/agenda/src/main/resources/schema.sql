CREATE TABLE IF NOT EXISTS perfiles_profesionales (
    profesional_id VARCHAR(36) PRIMARY KEY,
    especialidad VARCHAR(100) NOT NULL,
    descripcion VARCHAR(500) NOT NULL
);

CREATE TABLE IF NOT EXISTS horarios_profesionales (
    profesional_id VARCHAR(36) NOT NULL,
    dia INTEGER NOT NULL,
    inicio TIME NOT NULL,
    fin TIME NOT NULL,
    PRIMARY KEY (profesional_id, dia)
);

CREATE TABLE IF NOT EXISTS citas (
    id VARCHAR(36) PRIMARY KEY,
    paciente_id VARCHAR(36) NOT NULL,
    profesional_id VARCHAR(36) NOT NULL,
    servicio_id VARCHAR(255) NOT NULL,
    fecha DATE NOT NULL,
    hora TIME NOT NULL,
    motivo VARCHAR(300) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    duracion_minutos INTEGER NOT NULL,
    servicio_nombre VARCHAR(255),
    servicio_precio DECIMAL(12, 2),
    servicio_tipo VARCHAR(255),
    servicio_modalidad VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (servicio_id) REFERENCES servicios(id)
);

CREATE TABLE IF NOT EXISTS bloqueo_agenda (
    id INTEGER PRIMARY KEY
);
