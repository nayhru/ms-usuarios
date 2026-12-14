# ms-usuarios

Microservicio de control de usuarios e inicio de sesión del **Sistema de Foros en Línea**.
Trabaja junto con [ms-foro](../ms-foro), que valida los tokens emitidos aquí.

Tecnologías: Java 21, Spring Boot, Spring Data JPA, Spring Security (JWT), Oracle Database y Maven.
Puerto: `8081`.

## Estructura

```
src/main/java/com/foro/usuarios
├── config       Seguridad, CORS y JWT
├── controller   Controladores REST
├── dto          Datos de entrada y salida, con sus validaciones
├── exception    Excepciones y manejo global de errores (@RestControllerAdvice)
├── model        Entidades JPA
├── repository   Repositorios JPA
└── service      Interfaces e implementaciones con la lógica de negocio
```

## Base de datos

Tablas `ROL`, `USUARIO` y `CODIGO_RECUPERACION`, definidas en `database/script_ms_usuarios.sql`. Las claves se
guardan cifradas con BCrypt. Sobre una base que ya existía, `database/migracion_sumativa3_ms_usuarios.sql` agrega
`CODIGO_RECUPERACION` y los 12 usuarios de la comunidad sin borrar datos.

| Usuario de prueba | Clave | Rol |
|---|---|---|
| admin | Admin2026* | ADMIN |
| moderador | Moderador2026* | MODERADOR |
| camila.rojas | Usuario2026* | USUARIO |
| diego.soto | Usuario2026* | USUARIO |
| javiera.munoz, matias.gonzalez, sofia.herrera, benjamin.silva, antonia.morales, tomas.reyes, fernanda.castro, vicente.araya, isidora.pizarro, martin.vargas, catalina.nunez, joaquin.espinoza | Usuario2026* | USUARIO |

## Roles

| Rol | Privilegios |
|---|---|
| ADMIN | Gestiona usuarios y roles; asigna roles y desactiva cuentas |
| MODERADOR | En este servicio, igual que USUARIO; en ms-foro modera contenido ajeno |
| USUARIO | Administra solo su propia cuenta |

## Endpoints

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/api/auth/login` | Público | Inicia sesión con nombre de usuario o correo y entrega el token |
| POST | `/api/auth/recuperar` | Público | Genera un código de 6 dígitos para restablecer la clave (envío de correo simulado: el código viene en la respuesta y vence en 15 minutos) |
| POST | `/api/auth/restablecer` | Público | Cambia la clave con el código vigente; el código queda usado |
| POST | `/api/usuarios` | Público | Registra un usuario con rol USUARIO |
| GET | `/api/usuarios?rol=` | ADMIN | Lista usuarios, con filtro opcional por rol |
| GET | `/api/usuarios/{id}` | Dueño o ADMIN | Obtiene un usuario |
| PUT | `/api/usuarios/{id}` | Dueño o ADMIN | Actualiza un usuario; rol y estado solo ADMIN. Para cambiar la propia clave se exige `claveActual` |
| DELETE | `/api/usuarios/{id}` | Dueño o ADMIN | Elimina un usuario |
| GET | `/api/roles`, `/api/roles/{id}` | ADMIN | Consulta roles |
| POST | `/api/roles` | ADMIN | Crea un rol |
| PUT | `/api/roles/{id}` | ADMIN | Actualiza un rol |
| DELETE | `/api/roles/{id}` | ADMIN | Elimina un rol sin usuarios asignados |

Las pruebas están en `postman/ms-usuarios.postman_collection.json`. Los logins guardan el token automáticamente.

## Configuración

Requisitos: JDK 21, una base Oracle Autonomous Database y su wallet.

1. Descomprime el wallet en la raíz del disco, por ejemplo `C:/Wallet_foro`. Las rutas con espacios fallan con `TNS_ADMIN`.
2. Ejecuta `database/script_ms_usuarios.sql` en la base de datos.
3. Copia `.env.example` como `.env` y completa la conexión. Este archivo no se sube a Git.
4. Levanta el servicio:

```bash
./mvnw spring-boot:run
```

Para correr las pruebas unitarias (no necesitan base de datos):

```bash
./mvnw test
```

## Docker

La imagen se construye en dos etapas (Maven y luego JRE 21) y no incluye el wallet ni el `.env`.

```bash
docker build -t ms-usuarios .
docker run -d --name ms-usuarios -p 8081:8081   --env-file .env   -e "DB_URL=jdbc:oracle:thin:@foro_tp?TNS_ADMIN=/app/wallet"   -v /ruta/al/Wallet_foro:/app/wallet:ro   ms-usuarios
```

En la nube el wallet se descarga desde un bucket S3 privado y las credenciales se leen desde AWS Secrets Manager.
