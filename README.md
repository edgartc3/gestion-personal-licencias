# Gestión de Personal – Red de Salud Huamanga

Sistema de registro de licencias y vacaciones, construido a partir del diseño de Figma
"Registro de vacaciones – Perú".

| Parte | Tecnología | Carpeta |
|---|---|---|
| Base de datos | SQL Server (localhost, autenticación de Windows) | `database/` |
| Backend (API REST) | Java 21 + Spring Boot 4.2 | `backend/` |
| Frontend | Angular 22 | `frontend/` |

## Requisitos

- SQL Server con la instancia `MSSQLSERVER` en ejecución.
- JDK 21 (en `C:\Program Files\Java\jdk-21...`). No hace falta instalar Maven: se usa `mvnw`.
- Node.js 24 y npm.

## 1. Base de datos (solo la primera vez)

```bash
sqlcmd -S localhost -E -C -f 65001 -i database/01_esquema.sql
```

```bash
sqlcmd -S localhost -E -C -f 65001 -i database/02_datos_iniciales.sql
```

```bash
sqlcmd -S localhost -E -C -f 65001 -i database/03_vacaciones_ganadas.sql
```

Crea la base `GestionPersonal` con las tablas `usuario`, `trabajador`, `tipo_registro` y `registro`,
y carga los 10 tipos de registro, 8 trabajadores de ejemplo y los registros 2026 de María Elena Quispe.

## 2. Backend (puerto 8080)

```bash
powershell -ExecutionPolicy Bypass -File backend/iniciar.ps1
```

El script usa el JDK 21 (el comando `java` del sistema apunta a Java 8), compila y arranca la API.

- **Conexión:** `backend/src/main/resources/application.properties`. Usa `integratedSecurity=true`
  (tu usuario de Windows). Maven copia la DLL `mssql-jdbc_auth` a `backend/target/native`.
- **Puerto de SQL Server:** tu instancia escucha hoy en el puerto TCP **64709**. Si cambia (por ejemplo,
  después de configurarla con puerto fijo 1433), define la variable de entorno `DB_PORT` o cambia el valor
  en `application.properties`.
- **Usuario inicial:** si la tabla `usuario` está vacía, al arrancar se crea el usuario definido en
  `app.usuario-inicial.*` de `application.properties`, con la contraseña guardada con BCrypt.
  La contraseña **no está en el repositorio**: defínela en la variable de entorno `APP_PASSWORD_INICIAL`
  antes del primer arranque (por ejemplo `$env:APP_PASSWORD_INICIAL = '...'` en PowerShell). Si no está
  definida, no se crea el usuario inicial.

## 3. Frontend (puerto 4200)

```bash
cd frontend && npm install && npm start
```

Abre http://localhost:4200. Las llamadas a `/api` se redirigen al backend mediante `frontend/proxy.conf.json`.

## Funcionalidad

- **Inicio de sesión** contra la tabla `usuario`, con mensaje de error si los datos son incorrectos.
- **Búsqueda de personal** por DNI o por apellidos y nombres.
- **Detalle del trabajador:**
  - 10 paneles de resumen (días del mes y del año; vacaciones usadas en el mes y en el año, y días pendientes por año según `vacacion_ganada`).
    Clic en un panel → lista de registros del año de ese tipo.
  - Calendario mensual (Hoy, ‹ ›):
    - clic en el espacio en blanco de un día → **Crear nuevo registro** con esa fecha;
    - clic en una barra → **detalle del registro** con los íconos **editar** (tipo y días) y **eliminar** (con confirmación).
- **Días que se cuentan:** las vacaciones cuentan días calendario (incluyen sábados y domingos);
  los demás tipos cuentan solo de lunes a viernes, pueden abarcar un fin de semana sin contarlo
  y no pueden empezar ni terminar en sábado o domingo.
- **Validaciones del backend:** fechas en orden, sin cruce con otros registros del trabajador y
  vacaciones dentro de los días pendientes (suma de `vacacion_ganada` activas).
- Pie de página con el copyright de edtucno.

## API

| Método | Ruta | Uso |
|---|---|---|
| POST | `/api/auth/login` · `/api/auth/logout` | Sesión (token Bearer) |
| GET | `/api/tipos-registro` | Catálogo de tipos |
| GET | `/api/trabajadores?q=` | Búsqueda |
| GET | `/api/trabajadores/{id}` | Datos del trabajador |
| GET | `/api/trabajadores/{id}/resumen?anio=&mes=` | Paneles |
| GET | `/api/trabajadores/{id}/registros?desde=&hasta=&tipoId=` | Registros en un rango |
| POST | `/api/trabajadores/{id}/registros` | Crear registro |
| GET / PUT / DELETE | `/api/registros/{id}` | Ver, editar o eliminar |

Las sesiones se guardan en memoria del backend: al reiniciarlo hay que volver a iniciar sesión.
