CREATE DATABASE IF NOT EXISTS nutrivida_acceso CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS nutrivida_agenda CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS nutrivida_historial CHARACTER SET utf8mb4;

GRANT ALL PRIVILEGES ON nutrivida_acceso.* TO 'nutrivida'@'%';
GRANT ALL PRIVILEGES ON nutrivida_agenda.* TO 'nutrivida'@'%';
GRANT ALL PRIVILEGES ON nutrivida_historial.* TO 'nutrivida'@'%';
