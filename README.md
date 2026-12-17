# NutriVida Backend

El repositorio contiene tres aplicaciones Spring Boot. Cada una genera su propio JAR, tiene su configuración y utiliza su propia base de datos.

| Carpeta | Puerto local | Responsabilidad |
| --- | --- | --- |
| `NutriVida_Backend/acceso` | 8081 | Usuarios, roles, registro y sesión JWT |
| `NutriVida_Backend/agenda` | 8082 | Profesionales, horarios, catálogo, citas y reportes |
| `NutriVida_Backend/historial` | 8083 | Mediciones, IMC y planes nutricionales |

`NutriVida_Backend/comun` es una biblioteca de comunicación interna. Acceso autentica las sesiones. Agenda e Historial comprueban la vigencia de la sesión por HTTP. Historial consulta a Agenda para validar las asignaciones clínicas.

## Ejecutar en local

Desde `NutriVida_Backend`, compila con Java 17 o superior y Maven.

```bash
mvn clean package
```

Define la misma variable `NUTRIVIDA_INTERNO_CLAVE` en los tres procesos. Debe contener un secreto aleatorio de al menos 32 caracteres. Para inicializar una cuenta administradora, define `NUTRIVIDA_ADMIN_CORREO` y `NUTRIVIDA_ADMIN_CLAVE` en Acceso.

Inicia un comando por terminal desde la misma carpeta.

```bash
java -jar acceso/target/nutrivida-acceso-0.0.1-SNAPSHOT.jar
java -jar agenda/target/nutrivida-agenda-0.0.1-SNAPSHOT.jar
java -jar historial/target/nutrivida-historial-0.0.1-SNAPSHOT.jar
```

El perfil local usa tres bases H2 en memoria. En el repositorio frontend, inicia Vite con `VITE_NUTRIVIDA_API=/api/v1`.

## AWS y MySQL

Activa `SPRING_PROFILES_ACTIVE=mysql` en cada proceso. Configura su juego de variables `NUTRIVIDA_ACCESO_DB_*`, `NUTRIVIDA_AGENDA_DB_*` o `NUTRIVIDA_HISTORIAL_DB_*` con sufijos `URL`, `USUARIO` y `CLAVE`. Mantén los servicios internos en loopback si corren en la misma EC2. Configura `NUTRIVIDA_JWT_CLAVE` en Acceso con una clave estable de al menos 32 bytes codificada en Base64.

El archivo `NutriVida_Backend/despliegue/nginx.conf` publica el frontend y conserva las rutas `/api/v1`. Ajusta la raíz al directorio de despliegue. Si existe una base previa, respáldala y migra los datos a las tres bases por dominio preservando los identificadores antes de cambiar Nginx al nuevo despliegue.

## Integrantes

- Eydan Pérez
- Rocío Canchada
