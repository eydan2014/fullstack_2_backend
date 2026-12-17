CREATE TABLE IF NOT EXISTS mediciones (
    id VARCHAR(36) PRIMARY KEY,
    orden_creacion BIGINT AUTO_INCREMENT UNIQUE,
    paciente_id VARCHAR(36) NOT NULL,
    profesional_id VARCHAR(36) NOT NULL,
    fecha DATE NOT NULL,
    peso DECIMAL(6,2) NOT NULL,
    altura DECIMAL(5,2) NOT NULL,
    cintura DECIMAL(5,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS planes_nutricionales (
    id VARCHAR(36) PRIMARY KEY,
    orden_creacion BIGINT AUTO_INCREMENT UNIQUE,
    paciente_id VARCHAR(36) NOT NULL,
    profesional_id VARCHAR(36) NOT NULL,
    profesional_nombre VARCHAR(100),
    fecha DATE NOT NULL,
    contenido VARCHAR(3000) NOT NULL
);
