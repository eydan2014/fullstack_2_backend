CREATE TABLE IF NOT EXISTS perfiles_profesionales (
    profesional_id VARCHAR(36) PRIMARY KEY,
    especialidad VARCHAR(100) NOT NULL,
    descripcion VARCHAR(500) NOT NULL,
    FOREIGN KEY (profesional_id) REFERENCES usuarios(id)
);

CREATE TABLE IF NOT EXISTS horarios_profesionales (
    profesional_id VARCHAR(36) NOT NULL,
    dia INTEGER NOT NULL,
    inicio TIME NOT NULL,
    fin TIME NOT NULL,
    PRIMARY KEY (profesional_id, dia),
    FOREIGN KEY (profesional_id) REFERENCES usuarios(id)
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
    FOREIGN KEY (paciente_id) REFERENCES usuarios(id),
    FOREIGN KEY (profesional_id) REFERENCES usuarios(id),
    FOREIGN KEY (servicio_id) REFERENCES servicios(id)
);

CREATE TABLE IF NOT EXISTS mediciones (
    id VARCHAR(36) PRIMARY KEY,
    paciente_id VARCHAR(36) NOT NULL,
    profesional_id VARCHAR(36) NOT NULL,
    fecha DATE NOT NULL,
    peso DECIMAL(6,2) NOT NULL,
    altura DECIMAL(5,2) NOT NULL,
    cintura DECIMAL(5,2) NOT NULL,
    FOREIGN KEY (paciente_id) REFERENCES usuarios(id),
    FOREIGN KEY (profesional_id) REFERENCES usuarios(id)
);

CREATE TABLE IF NOT EXISTS planes_nutricionales (
    id VARCHAR(36) PRIMARY KEY,
    paciente_id VARCHAR(36) NOT NULL,
    profesional_id VARCHAR(36) NOT NULL,
    fecha DATE NOT NULL,
    contenido VARCHAR(3000) NOT NULL,
    FOREIGN KEY (paciente_id) REFERENCES usuarios(id),
    FOREIGN KEY (profesional_id) REFERENCES usuarios(id)
);
