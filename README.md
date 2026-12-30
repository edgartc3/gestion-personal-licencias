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

## Producción (contenedores)

Dos contenedores, `backend` y `web` (Nginx con Angular compilado, que reenvía `/api`), en el servidor `192.168.1.7`.
La base de datos es el SQL Server instalado en ese servidor. Se necesita Docker con contenedores Linux.

1. En SQL Server: base `GestionPersonal` ya creada o restaurada, autenticación mixta, TCP/IP en el puerto 1433 y el usuario de la
   base con lectura y escritura.
2. Copiar `.env.example` como `.env` y completar la contraseña (`.env` no se sube al repositorio).
3. `docker compose up -d --build` y entrar a `http://192.168.1.7`.

- Estado y log: `docker compose ps`, `docker compose logs -f backend`.
- Actualizar: `git pull` y repetir el paso 3 (si cambió el esquema, ejecutar antes `database/01_esquema.sql`).
- Configuración: `backend/src/main/resources/application-prod.properties` (perfil `prod`). Hora de Perú fijada en `docker-compose.yml`.

## Funcionalidad

- **Inicio de sesión** contra la tabla `usuario`, con mensaje de error si los datos son incorrectos.
- **Búsqueda de personal** por DNI o por apellidos y nombres.
  - El administrador puede **crear un trabajador** («Nuevo trabajador») y **editar** los datos personales y laborales de los que encuentra.
  - Solo él encuentra también a los **inactivos**, para editarlos o reactivarlos. El detalle, los registros y el reporte de un inactivo
    no se pueden ver (también lo impide el backend).
  - **Reingreso:** cierra el periodo anterior (pasa a `periodo_laboral`) y abre otro, en el mismo o en otro establecimiento. Los días
    entre periodos quedan deshabilitados en el calendario y no generan vacaciones. En el Kardex figura cada mes con el
    establecimiento, cargo y régimen que tenía entonces.
  - El documento no se repite, el DNI tiene 8 dígitos y las fechas de labores no pueden dejar fuera registros existentes.
- **Detalle del trabajador:**
  - 10 paneles de resumen (días del mes y del año; vacaciones usadas en el mes y en el año, y días pendientes por año según `vacacion`).
    Clic en un panel → lista de registros del año de ese tipo.
  - Calendario mensual (Hoy, ‹ ›):
    - clic en el espacio en blanco de un día → **Crear nuevo registro** con esa fecha;
    - clic en una barra → **detalle del registro** con los íconos **editar** (tipo y días) y **eliminar** (con confirmación).
- **Días que se cuentan:** todos los tipos cuentan días calendario, incluidos sábados y domingos,
  y pueden empezar o terminar cualquier día de la semana.
- **Validaciones del backend:** fechas en orden, sin cruce con otros registros del trabajador y
  vacaciones dentro del saldo del año elegido (`vacacion.dias` menos la suma de `vacacion_uso.dias`).
- **Inicio y fin de labores:** `trabajador.fecha_inicio` (vacía = no se conoce) y `fecha_fin` (vacía = sigue laborando).
  Los días anteriores al inicio salen deshabilitados en el calendario y el backend no admite registros en ellos.
- **Adelanto de vacaciones:** si no quedan días pendientes de años anteriores, se pueden usar las del año en curso hasta lo
  generado antes de la fecha desde (D. Leg. 1405 y D.S. 013-2019-PCM; igual para 276 y CAS): 30 días por año, 2.5 por mes.
  No generan días las faltas, las licencias por motivos particulares o sin goce, ni la enfermedad que pase de 60 días al año.
  Se guarda en `vacacion` con estado 3 (adelanto) y `dias` en NULL. El 1 de enero siguiente el job le pone los días
  ganados (o los ingresa un administrador): la fila pasa a activo con lo adelantado ya descontado.
- **Vacaciones ganadas sin registrar:** el detalle del trabajador avisa qué años faltan, desde el año de inicio de labores
  (mínimo 2024) hasta el anterior al actual.
  Solo el administrador puede registrarlas (`POST /api/trabajadores/{id}/vacaciones`), con los días de cada año.
  El formulario muestra como referencia el estimado de cada año (misma regla que el adelanto) y lo ya adelantado; no se guarda.
  Las ya registradas (a mano o por el job) las corrige el administrador desde «días pendientes», sin bajar de lo ya usado.
- **Vacaciones ganadas:** las de un año se generan el 1 de enero del siguiente (en 2026 se usan las de 2025 y
  anteriores). Al registrar vacaciones se elige de qué año se descuentan, y queda guardado en `vacacion_uso`. Cada registro usa un solo año:
  si los días superan su saldo se rechaza, y los demás días se registran aparte con otro año. Al eliminar un registro, sus días vuelven al saldo.
- **Job del 1 de enero** (`VacacionesAnualesJob`): registra las vacaciones ganadas del año que terminó a todos los trabajadores activos.
  - Las de 2026, con 30 días; desde las de 2027, con el estimado de cada uno (nunca menos que lo que ya adelantó).
  - Completa los adelantos y no cambia las que ya registró un administrador.
  - El resultado queda en `job_ejecucion` (`CORRECTO` o `ERROR`). Si falla, una revisión lo repite cada hora
    solo hasta que queda en `CORRECTO`. Al arrancar se comprueba una vez, por si el servidor estuvo apagado el 1 de enero. Para desactivarlo: `app.jobs.activos=false`.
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
| POST | `/api/trabajadores` | Crear trabajador (administrador) |
| PUT | `/api/trabajadores/{id}` | Editar sus datos personales y laborales (administrador) |
| GET | `/api/trabajadores/{id}/datos` | Datos para el formulario de edición (administrador) |
| POST | `/api/trabajadores/{id}/reingreso` | Registrar reingreso (administrador) |
| GET | `/api/trabajadores/catalogos` | Cargos, profesiones, establecimientos, etc. (administrador) |
| GET | `/api/trabajadores/{id}/resumen?anio=&mes=` | Paneles |
| GET | `/api/trabajadores/{id}/registros?desde=&hasta=&tipoId=` | Registros en un rango |
| POST | `/api/trabajadores/{id}/registros` | Crear registro |
| GET | `/api/trabajadores/{id}/vacaciones/faltantes` | Años sin vacaciones ganadas, desde el de ingreso (mínimo 2024) |
| POST | `/api/trabajadores/{id}/vacaciones` | Registrar vacaciones ganadas (administrador) |
| PUT | `/api/trabajadores/{id}/vacaciones` | Corregir las ya registradas de un año (administrador) |
| GET | `/api/trabajadores/{id}/vacaciones/estimados?anio=` | Días ganados estimados del año o de cada uno que falta (administrador) |
| GET | `/api/trabajadores/{id}/vacaciones/adelanto?desde=` | Estimado del año y días que se pueden adelantar |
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
