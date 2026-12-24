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
sqlcmd -S localhost -E -C -b -f 65001 -i database/05_feriados_fijos.sql
```

```bash
powershell -ExecutionPolicy Bypass -File database/cargar_personal.ps1 -Excel "C:\ruta\personal.xlsx"
```

El último comando carga los trabajadores y sus catálogos (`distrito`, `establecimiento`, `cargo`, `condicion_laboral`,
`tipo_documento`, `genero` y `profesion`) desde el Excel de RR. HH. Se puede repetir con un Excel actualizado: agrega y actualiza, no elimina.
**El Excel tiene datos personales: no lo suba al repositorio** (`.gitignore` excluye los `.xlsx`).

Si la base se creó con el esquema anterior (columna `apellidos`), haga una copia de seguridad y ejecute antes
`database/00_migrar_personal.sql`: **elimina los trabajadores, registros y vacaciones ganadas existentes**.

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
  definida, no se crea el usuario inicial. Se crea como **administrador**.
- **Bases con usuarios anteriores:** al volver a ejecutar `database/01_esquema.sql` quedan como usuarios normales de la sede.
  Para nombrar al primer administrador: `UPDATE dbo.usuario SET rol = 'ADMIN' WHERE username = '...'`.

## 3. Frontend (puerto 4200)

```bash
cd frontend && npm install && npm start
```

Abre http://localhost:4200. Las llamadas a `/api` se redirigen al backend mediante `frontend/proxy.conf.json`.

## Funcionalidad

- **Inicio de sesión** contra la tabla `usuario`, con mensaje de error si los datos son incorrectos.
- **Búsqueda de personal** por DNI o por apellidos y nombres.
- **Detalle del trabajador:**
  - 10 paneles de resumen (días del mes y del año; vacaciones usadas en el mes y en el año, y días pendientes por año según `vacacion`).
    Clic en un panel → lista de registros del año de ese tipo.
  - Calendario mensual (Hoy, ‹ ›):
    - clic en el espacio en blanco de un día → **Crear nuevo registro** con esa fecha;
    - clic en una barra → **detalle del registro** con los íconos **editar** (tipo y días) y **eliminar** (con confirmación).
- **Días que se cuentan:** las vacaciones cuentan días calendario (incluyen sábados y domingos);
  los demás tipos cuentan solo de lunes a viernes, pueden abarcar un fin de semana sin contarlo
  y no pueden empezar ni terminar en sábado o domingo.
- **Validaciones del backend:** fechas en orden, sin cruce con otros registros del trabajador y
  vacaciones dentro del saldo del año elegido (`vacacion.dias` menos la suma de `vacacion_uso.dias`).
- **Vacaciones ganadas:** las de un año se generan el 1 de enero del siguiente (en 2026 se usan las de 2025 y
  anteriores). Al registrar vacaciones se elige de qué año se descuentan, y queda guardado en `vacacion_uso`. Cada registro usa un solo año:
  si los días superan su saldo se rechaza, y los demás días se registran aparte con otro año. Al eliminar un registro, sus días vuelven al saldo.
- **Usuarios** (enlace en el encabezado, `/usuarios`, solo para administradores): crear, editar, desactivar y eliminar.
  - **Administrador:** gestiona usuarios y feriados, y opera sobre el personal de todos los establecimientos.
  - **Normal de HUAMANGA** (Renaes de `app.sede.renaes`): opera sobre el personal de todos los establecimientos.
  - **Normal de otro establecimiento:** opera solo sobre el personal del suyo (búsqueda, detalle, registros, PDF y Kardex).
  - Al crear, se busca al trabajador (por DNI, nombre o establecimiento, también combinados: «belen quispe») y se completan nombre, establecimiento, usuario (dos primeras letras del nombre +
    apellido paterno, con un correlativo si ya existe: `edtucno`, `edtucno1`…) y una contraseña segura generada al azar.
  - Los cambios de rol, establecimiento o estado valen de inmediato. Un usuario que ya creó registros o feriados no se
    puede eliminar, porque se conserva como su autor: se desactiva.
- **Feriados** (enlace en el encabezado, `/feriados`, solo para administradores; los demás los ven en el calendario):
  - `feriado_fijo` es la plantilla: día y mes que se repiten cada año.
  - `feriado` tiene los de cada año. Se generan copiando la plantilla y luego se pueden trasladar a otro día de ese año,
    con la disposición que lo sustenta; también se agregan los que cambian de fecha (Jueves y Viernes Santo) o los de un solo año.
  - Trasladar un feriado no cambia la plantilla, y cambiar la plantilla no modifica los años ya generados.
  - En el calendario del trabajador se resaltan en amarillo, con su nombre.
  - Por ahora no intervienen en el conteo de días de licencias ni vacaciones.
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
| GET / POST | `/api/usuarios` | Listar y crear usuarios (administrador) |
| PUT / DELETE | `/api/usuarios/{id}` | Editar o eliminar un usuario (administrador) |
| GET | `/api/establecimientos` | Establecimientos (administrador) |
| GET / POST | `/api/feriados-fijos` | Plantilla: listar y agregar |
| PUT / DELETE | `/api/feriados-fijos/{id}` | Plantilla: editar o eliminar |
| GET | `/api/feriados?anio=` | Feriados de un año |
| POST | `/api/feriados/generar?anio=` | Copiar al año los que faltan de la plantilla |
| POST | `/api/feriados` | Agregar un feriado |
| PUT / DELETE | `/api/feriados/{id}` | Editar, trasladar o eliminar |

Las sesiones se guardan en memoria del backend: al reiniciarlo hay que volver a iniciar sesión.
