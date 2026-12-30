/* =========================================================================
   Gestión de Personal – Red de Salud Huamanga
   Registro de licencias y vacaciones
   Script 01: creación de la base de datos y las tablas (SQL Server)
   Ejecutar con:  sqlcmd -S localhost -E -C -i 01_esquema.sql
   ========================================================================= */

IF DB_ID(N'GestionPersonal') IS NULL
    CREATE DATABASE GestionPersonal;
GO

USE GestionPersonal;
GO

/* ---------- Usuarios del sistema (inicio de sesión) ---------- */
IF OBJECT_ID(N'dbo.usuario', N'U') IS NULL
CREATE TABLE dbo.usuario (
    id              INT IDENTITY(1,1) CONSTRAINT pk_usuario PRIMARY KEY,
    username        VARCHAR(50)   NOT NULL CONSTRAINT uq_usuario_username UNIQUE,
    password_hash   VARCHAR(100)  NOT NULL,          -- BCrypt
    nombre_completo NVARCHAR(150) NOT NULL,
    area            NVARCHAR(100) NULL,              -- ya no se pide al crear usuarios
    activo          BIT           NOT NULL CONSTRAINT df_usuario_activo DEFAULT (1),
    creado_en       DATETIME2(0)  NOT NULL CONSTRAINT df_usuario_creado DEFAULT (SYSDATETIME())
);
GO

/* Bases creadas antes: el área era obligatoria */
IF COLUMNPROPERTY(OBJECT_ID(N'dbo.usuario'), N'area', 'AllowsNull') = 0
    ALTER TABLE dbo.usuario ALTER COLUMN area NVARCHAR(100) NULL;
GO

/* ---------- Catálogos de personal (se cargan del Excel con cargar_personal.ps1) ---------- */
IF OBJECT_ID(N'dbo.distrito', N'U') IS NULL
CREATE TABLE dbo.distrito (
    id            INT IDENTITY(1,1) CONSTRAINT pk_distrito PRIMARY KEY,
    ubigeo        CHAR(6)       NOT NULL CONSTRAINT uq_distrito_ubigeo UNIQUE,
    nombre        NVARCHAR(80)  NOT NULL,
    provincia     NVARCHAR(80)  NOT NULL,
    departamento  NVARCHAR(80)  NOT NULL
);
GO

IF OBJECT_ID(N'dbo.establecimiento', N'U') IS NULL
CREATE TABLE dbo.establecimiento (
    id             INT IDENTITY(1,1) CONSTRAINT pk_establecimiento PRIMARY KEY,
    codigo_renaes  VARCHAR(10)   NOT NULL CONSTRAINT uq_establecimiento_renaes UNIQUE,
    nombre         NVARCHAR(120) NOT NULL,
    distrito_id    INT           NOT NULL CONSTRAINT fk_establecimiento_distrito REFERENCES dbo.distrito(id)
);
GO

/* ---------- Rol y establecimiento de cada usuario ----------
   ADMIN: gestiona usuarios y feriados, y ve todos los establecimientos.
   NORMAL: ve los trabajadores de su establecimiento; si es la sede HUAMANGA (13050100), los de todos. */
IF COL_LENGTH(N'dbo.usuario', N'rol') IS NULL
    ALTER TABLE dbo.usuario ADD
        rol VARCHAR(10) NOT NULL CONSTRAINT df_usuario_rol DEFAULT ('NORMAL'),
        establecimiento_id INT NULL CONSTRAINT fk_usuario_establecimiento REFERENCES dbo.establecimiento(id);
GO
IF OBJECT_ID(N'dbo.ck_usuario_rol', N'C') IS NULL
BEGIN
    -- Los usuarios que ya existían conservan su acceso: normales de la sede HUAMANGA
    UPDATE dbo.usuario SET establecimiento_id = (SELECT id FROM dbo.establecimiento WHERE codigo_renaes = '13050100')
    WHERE establecimiento_id IS NULL;
    -- Sin establecimientos cargados no pueden ser normales
    UPDATE dbo.usuario SET rol = 'ADMIN' WHERE establecimiento_id IS NULL;
    ALTER TABLE dbo.usuario ADD CONSTRAINT ck_usuario_rol
        CHECK (rol = 'ADMIN' OR (rol = 'NORMAL' AND establecimiento_id IS NOT NULL));
END
GO

IF OBJECT_ID(N'dbo.cargo', N'U') IS NULL
CREATE TABLE dbo.cargo (
    id      INT IDENTITY(1,1) CONSTRAINT pk_cargo PRIMARY KEY,
    codigo  VARCHAR(10)   NOT NULL CONSTRAINT uq_cargo_codigo UNIQUE,     -- p. ej. CA168
    nombre  NVARCHAR(120) NOT NULL CONSTRAINT uq_cargo_nombre UNIQUE
);
GO

IF OBJECT_ID(N'dbo.condicion_laboral', N'U') IS NULL
CREATE TABLE dbo.condicion_laboral (
    id      INT IDENTITY(1,1) CONSTRAINT pk_condicion_laboral PRIMARY KEY,
    nombre  NVARCHAR(60)  NOT NULL CONSTRAINT uq_condicion_laboral_nombre UNIQUE
);
GO

IF OBJECT_ID(N'dbo.genero', N'U') IS NULL
CREATE TABLE dbo.genero (
    id      INT IDENTITY(1,1) CONSTRAINT pk_genero PRIMARY KEY,
    nombre  NVARCHAR(20)  NOT NULL CONSTRAINT uq_genero_nombre UNIQUE
);
GO

IF OBJECT_ID(N'dbo.profesion', N'U') IS NULL
CREATE TABLE dbo.profesion (
    id      INT IDENTITY(1,1) CONSTRAINT pk_profesion PRIMARY KEY,
    nombre  NVARCHAR(120) NOT NULL CONSTRAINT uq_profesion_nombre UNIQUE
);
GO

IF OBJECT_ID(N'dbo.tipo_documento', N'U') IS NULL
CREATE TABLE dbo.tipo_documento (
    id      INT IDENTITY(1,1) CONSTRAINT pk_tipo_documento PRIMARY KEY,
    nombre  NVARCHAR(30)  NOT NULL CONSTRAINT uq_tipo_documento_nombre UNIQUE   -- p. ej. DNI, Carnet Extranjeria
);
GO

/* ---------- Trabajadores ---------- */
IF OBJECT_ID(N'dbo.trabajador', N'U') IS NULL
CREATE TABLE dbo.trabajador (
    id                    INT IDENTITY(1,1) CONSTRAINT pk_trabajador PRIMARY KEY,
    dni                   VARCHAR(12)   NOT NULL CONSTRAINT uq_trabajador_dni UNIQUE,  -- número de documento
    tipo_documento_id     INT           NOT NULL CONSTRAINT fk_trabajador_tipo_documento REFERENCES dbo.tipo_documento(id),
    apellido_paterno      NVARCHAR(60)  NOT NULL,
    apellido_materno      NVARCHAR(60)  NULL,              -- hay extranjeros con un solo apellido
    nombres               NVARCHAR(100) NOT NULL,
    genero_id             INT           NOT NULL CONSTRAINT fk_trabajador_genero REFERENCES dbo.genero(id),
    profesion_id          INT           NULL     CONSTRAINT fk_trabajador_profesion REFERENCES dbo.profesion(id),
    cargo_id              INT           NOT NULL CONSTRAINT fk_trabajador_cargo REFERENCES dbo.cargo(id),
    condicion_laboral_id  INT           NOT NULL CONSTRAINT fk_trabajador_condicion REFERENCES dbo.condicion_laboral(id),
    establecimiento_id    INT           NOT NULL CONSTRAINT fk_trabajador_establecimiento REFERENCES dbo.establecimiento(id),
    regimen_laboral       NVARCHAR(30)  NOT NULL,          -- p. ej. Regimen 276
    activo                BIT           NOT NULL CONSTRAINT df_trabajador_activo DEFAULT (1),
    fecha_inicio          DATE          NULL,              -- inicio de labores (NULL = no se conoce)
    fecha_fin             DATE          NULL,              -- fin de labores (NULL = sigue laborando)
    CONSTRAINT ck_trabajador_labores CHECK (fecha_fin >= fecha_inicio)
);
GO

/* Bases creadas antes: se agregan las fechas de inicio y fin de labores. */
IF COL_LENGTH(N'dbo.trabajador', N'fecha_inicio') IS NULL
    ALTER TABLE dbo.trabajador ADD fecha_inicio DATE NULL, fecha_fin DATE NULL,
        CONSTRAINT ck_trabajador_labores CHECK (fecha_fin >= fecha_inicio);
GO

/* ---------- Periodos de labores anteriores ----------
   El periodo actual (o el último) está en trabajador; al registrar un reingreso, sus datos laborales pasan aquí
   y en trabajador quedan los nuevos, que pueden ser de otro establecimiento. */
IF OBJECT_ID(N'dbo.periodo_laboral', N'U') IS NULL
CREATE TABLE dbo.periodo_laboral (
    id                    INT IDENTITY(1,1) CONSTRAINT pk_periodo_laboral PRIMARY KEY,
    trabajador_id         INT           NOT NULL CONSTRAINT fk_periodo_trabajador REFERENCES dbo.trabajador(id),
    establecimiento_id    INT           NOT NULL CONSTRAINT fk_periodo_establecimiento REFERENCES dbo.establecimiento(id),
    cargo_id              INT           NOT NULL CONSTRAINT fk_periodo_cargo REFERENCES dbo.cargo(id),
    condicion_laboral_id  INT           NOT NULL CONSTRAINT fk_periodo_condicion REFERENCES dbo.condicion_laboral(id),
    regimen_laboral       NVARCHAR(30)  NOT NULL,
    fecha_inicio          DATE          NULL,              -- NULL = no se conoce
    fecha_fin             DATE          NOT NULL,
    CONSTRAINT ck_periodo_fechas CHECK (fecha_fin >= fecha_inicio),
    CONSTRAINT uq_periodo_fin UNIQUE (trabajador_id, fecha_fin)
);
GO

/* Bases creadas antes: el tipo de documento era un texto en trabajador; se pasa a su tabla sin perder datos.
   Con EXEC porque las columnas cambian dentro del mismo bloque. */
IF COL_LENGTH(N'dbo.trabajador', N'tipo_documento') IS NOT NULL
BEGIN
    SET XACT_ABORT ON;
    BEGIN TRANSACTION;
    EXEC (N'INSERT INTO dbo.tipo_documento (nombre)
            SELECT DISTINCT tipo_documento FROM dbo.trabajador t
            WHERE NOT EXISTS (SELECT 1 FROM dbo.tipo_documento d WHERE d.nombre = t.tipo_documento)');
    EXEC (N'ALTER TABLE dbo.trabajador ADD tipo_documento_id INT NULL
            CONSTRAINT fk_trabajador_tipo_documento REFERENCES dbo.tipo_documento(id)');
    EXEC (N'UPDATE t SET tipo_documento_id = d.id
            FROM dbo.trabajador t JOIN dbo.tipo_documento d ON d.nombre = t.tipo_documento');
    EXEC (N'ALTER TABLE dbo.trabajador ALTER COLUMN tipo_documento_id INT NOT NULL');
    EXEC (N'ALTER TABLE dbo.trabajador DROP CONSTRAINT df_trabajador_tipo_doc');
    EXEC (N'ALTER TABLE dbo.trabajador DROP COLUMN tipo_documento');
    COMMIT;
END
GO

/* ---------- Tipos de registro (licencias, vacaciones, faltas…) ---------- */
IF OBJECT_ID(N'dbo.tipo_registro', N'U') IS NULL
CREATE TABLE dbo.tipo_registro (
    id            INT           NOT NULL CONSTRAINT pk_tipo_registro PRIMARY KEY,
    codigo        VARCHAR(30)   NOT NULL CONSTRAINT uq_tipo_registro_codigo UNIQUE,
    nombre        NVARCHAR(80)  NOT NULL,
    nombre_corto  NVARCHAR(40)  NOT NULL,     -- texto de la barra del calendario
    color         CHAR(7)       NOT NULL,     -- #RRGGBB
    orden         INT           NOT NULL
);
GO

/* ---------- Registros (cada licencia / vacación / falta) ---------- */
IF OBJECT_ID(N'dbo.registro', N'U') IS NULL
CREATE TABLE dbo.registro (
    id              INT IDENTITY(1,1) CONSTRAINT pk_registro PRIMARY KEY,
    trabajador_id   INT           NOT NULL CONSTRAINT fk_registro_trabajador REFERENCES dbo.trabajador(id),
    tipo_id         INT           NOT NULL CONSTRAINT fk_registro_tipo REFERENCES dbo.tipo_registro(id),
    fecha_desde     DATE          NOT NULL,
    fecha_hasta     DATE          NOT NULL,
    documento       NVARCHAR(150) NULL,
    creado_por      INT           NULL CONSTRAINT fk_registro_usuario REFERENCES dbo.usuario(id),
    creado_en       DATETIME2(0)  NOT NULL CONSTRAINT df_registro_creado DEFAULT (SYSDATETIME()),
    modificado_en   DATETIME2(0)  NULL,
    CONSTRAINT ck_registro_fechas CHECK (fecha_hasta >= fecha_desde)
);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'ix_registro_trabajador_fechas')
    CREATE INDEX ix_registro_trabajador_fechas ON dbo.registro (trabajador_id, fecha_desde, fecha_hasta);
GO

/* Bases creadas antes: la tabla vacacion se llamaba vacacion_ganada (se conservan sus datos) */
IF OBJECT_ID(N'dbo.vacacion_ganada', N'U') IS NOT NULL AND OBJECT_ID(N'dbo.vacacion', N'U') IS NULL
BEGIN
    SET XACT_ABORT ON;
    BEGIN TRANSACTION;
    EXEC sp_rename N'dbo.vacacion_ganada', N'vacacion';
    -- Las restricciones llevan el nombre de la tabla: pk_, fk_, uq_, ck_ y df_
    DECLARE @sql NVARCHAR(MAX) = N'';
    SELECT @sql += N'EXEC sp_rename N''dbo.' + name + N''', N''' + REPLACE(name, N'vacacion_ganada', N'vacacion') + N''', N''OBJECT'';'
    FROM sys.objects
    WHERE parent_object_id = OBJECT_ID(N'dbo.vacacion') AND name LIKE N'%vacacion[_]ganada%';
    EXEC sp_executesql @sql;
    COMMIT;
END
GO

/* ---------- Vacaciones ganadas (días de vacaciones generados por periodo) ----------
   estado: 0 = inactivo, 1 = activo, 2 = usado, 3 = adelanto
   dias es NULL solo en un adelanto: el administrador lo ingresa al año siguiente, al registrar las ganadas. */
IF OBJECT_ID(N'dbo.vacacion', N'U') IS NULL
CREATE TABLE dbo.vacacion (
    id              INT IDENTITY(1,1) CONSTRAINT pk_vacacion PRIMARY KEY,
    trabajador_id   INT           NOT NULL CONSTRAINT fk_vacacion_trabajador REFERENCES dbo.trabajador(id),
    anio            SMALLINT      NOT NULL,           -- año al que corresponden los días de vacaciones
    dias            INT           NULL,               -- NULL solo si estado = 3 (adelanto)
    estado          TINYINT       NOT NULL CONSTRAINT df_vacacion_estado DEFAULT (1),
    periodo_desde   DATE          NOT NULL,           -- inicio del año de servicio que genera el derecho
    periodo_hasta   DATE          NOT NULL,           -- fin del año de servicio
    documento       NVARCHAR(150) NULL,               -- resolución o documento que lo sustenta
    observacion     NVARCHAR(300) NULL,
    creado_por      INT           NULL CONSTRAINT fk_vacacion_usuario REFERENCES dbo.usuario(id),
    creado_en       DATETIME2(0)  NOT NULL CONSTRAINT df_vacacion_creado DEFAULT (SYSDATETIME()),
    modificado_en   DATETIME2(0)  NULL,
    CONSTRAINT ck_vacacion_anio    CHECK (anio BETWEEN 1990 AND 2100),
    CONSTRAINT ck_vacacion_dias    CHECK (dias > 0),
    CONSTRAINT ck_vacacion_estado  CHECK (estado IN (0, 1, 2, 3)),  -- inactivo, activo, usado, adelanto
    CONSTRAINT ck_vacacion_adelanto CHECK ((estado = 3 AND dias IS NULL) OR (estado <> 3 AND dias IS NOT NULL)),
    CONSTRAINT ck_vacacion_periodo CHECK (periodo_hasta >= periodo_desde),
    CONSTRAINT uq_vacacion_anio UNIQUE (trabajador_id, anio)
);
GO

/* Bases creadas antes: se agrega el estado 3 (adelanto: año en curso, aún sin vacaciones ganadas registradas). */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'ck_vacacion_estado' AND definition LIKE N'%(3)%')
BEGIN
    ALTER TABLE dbo.vacacion DROP CONSTRAINT ck_vacacion_estado;
    ALTER TABLE dbo.vacacion ADD CONSTRAINT ck_vacacion_estado CHECK (estado IN (0, 1, 2, 3));
END
GO

/* Bases creadas antes: dias pasa a admitir NULL y se vacía en los adelantos ya registrados (guardaban el estimado). */
IF OBJECT_ID(N'dbo.ck_vacacion_adelanto', N'C') IS NULL
BEGIN
    SET XACT_ABORT ON;
    BEGIN TRANSACTION;
    ALTER TABLE dbo.vacacion DROP CONSTRAINT ck_vacacion_dias;
    ALTER TABLE dbo.vacacion ALTER COLUMN dias INT NULL;
    ALTER TABLE dbo.vacacion ADD CONSTRAINT ck_vacacion_dias CHECK (dias > 0);
    UPDATE dbo.vacacion SET dias = NULL WHERE estado = 3;
    ALTER TABLE dbo.vacacion ADD CONSTRAINT ck_vacacion_adelanto
        CHECK ((estado = 3 AND dias IS NULL) OR (estado <> 3 AND dias IS NOT NULL));
    COMMIT;
END
GO

/* ---------- Uso de vacaciones (de qué año se descuentan los días de cada registro de vacaciones) ----------
   Saldo de un año = vacacion.dias - suma de vacacion_uso.dias. Al eliminar el registro, los días vuelven al saldo.
   Hoy cada registro usa un solo año (lo valida el backend). */
IF OBJECT_ID(N'dbo.vacacion_uso', N'U') IS NULL
CREATE TABLE dbo.vacacion_uso (
    id              INT IDENTITY(1,1) CONSTRAINT pk_vacacion_uso PRIMARY KEY,
    registro_id     INT           NOT NULL CONSTRAINT fk_vacacion_uso_registro REFERENCES dbo.registro(id) ON DELETE CASCADE,
    vacacion_id     INT           NOT NULL CONSTRAINT fk_vacacion_uso_vacacion REFERENCES dbo.vacacion(id),
    dias            INT           NOT NULL,
    CONSTRAINT ck_vacacion_uso_dias CHECK (dias > 0),
    CONSTRAINT uq_vacacion_uso UNIQUE (registro_id, vacacion_id)
);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'ix_vacacion_uso_vacacion')
    CREATE INDEX ix_vacacion_uso_vacacion ON dbo.vacacion_uso (vacacion_id);
GO

/* ---------- Ejecuciones de los jobs ----------
   Una fila por job y año. El backend repite el job hasta que su fila quede en CORRECTO. */
IF OBJECT_ID(N'dbo.job_ejecucion', N'U') IS NULL
CREATE TABLE dbo.job_ejecucion (
    id              INT IDENTITY(1,1) CONSTRAINT pk_job_ejecucion PRIMARY KEY,
    job             VARCHAR(50)   NOT NULL,
    anio            SMALLINT      NOT NULL,           -- año de las vacaciones ganadas
    estado          VARCHAR(10)   NOT NULL,
    intentos        INT           NOT NULL,
    registrados     INT           NOT NULL,           -- trabajadores a los que se les puso los días
    omitidos        INT           NOT NULL,           -- activos que ya los tenían o que no ganaron ninguno
    mensaje         NVARCHAR(500) NULL,               -- error del último intento
    ejecutado_en    DATETIME2(0)  NOT NULL,           -- último intento
    CONSTRAINT ck_job_ejecucion_estado CHECK (estado IN ('CORRECTO', 'ERROR')),
    CONSTRAINT uq_job_ejecucion UNIQUE (job, anio)
);
GO

/* ---------- Feriados fijos (plantilla: se repiten cada año en el mismo día y mes) ---------- */
IF OBJECT_ID(N'dbo.feriado_fijo', N'U') IS NULL
CREATE TABLE dbo.feriado_fijo (
    id              INT IDENTITY(1,1) CONSTRAINT pk_feriado_fijo PRIMARY KEY,
    mes             TINYINT       NOT NULL,
    dia             TINYINT       NOT NULL,
    nombre          NVARCHAR(100) NOT NULL,
    CONSTRAINT uq_feriado_fijo_dia UNIQUE (mes, dia),
    -- 2023 no es bisiesto: el 29 de febrero no se admite porque no existe todos los años
    CONSTRAINT ck_feriado_fijo_dia CHECK (TRY_CONVERT(DATE, CONCAT('2023', RIGHT(CONCAT('0', mes), 2), RIGHT(CONCAT('0', dia), 2)), 112) IS NOT NULL)
);
GO

/* ---------- Feriados de cada año ----------
   Se copian de la plantilla y luego se pueden trasladar a otro día solo en ese año.
   fecha_original: fecha según la plantilla; NULL si el feriado se agregó a mano.
   Trasladado = fecha distinta de fecha_original. */
IF OBJECT_ID(N'dbo.feriado', N'U') IS NULL
CREATE TABLE dbo.feriado (
    id              INT IDENTITY(1,1) CONSTRAINT pk_feriado PRIMARY KEY,
    anio            SMALLINT      NOT NULL,
    fecha           DATE          NOT NULL CONSTRAINT uq_feriado_fecha UNIQUE,
    fecha_original  DATE          NULL,
    feriado_fijo_id INT           NULL CONSTRAINT fk_feriado_fijo REFERENCES dbo.feriado_fijo(id) ON DELETE SET NULL,
    nombre          NVARCHAR(100) NOT NULL,
    documento       NVARCHAR(150) NULL,               -- disposición que lo declara o lo traslada
    creado_por      INT           NULL CONSTRAINT fk_feriado_usuario REFERENCES dbo.usuario(id),
    creado_en       DATETIME2(0)  NOT NULL CONSTRAINT df_feriado_creado DEFAULT (SYSDATETIME()),
    modificado_en   DATETIME2(0)  NULL,
    CONSTRAINT ck_feriado_anio CHECK (anio BETWEEN 1990 AND 2100 AND YEAR(fecha) = anio)
);
GO
