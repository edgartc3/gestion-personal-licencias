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
    area            NVARCHAR(100) NOT NULL,
    activo          BIT           NOT NULL CONSTRAINT df_usuario_activo DEFAULT (1),
    creado_en       DATETIME2(0)  NOT NULL CONSTRAINT df_usuario_creado DEFAULT (SYSDATETIME())
);
GO

/* ---------- Trabajadores ---------- */
IF OBJECT_ID(N'dbo.trabajador', N'U') IS NULL
CREATE TABLE dbo.trabajador (
    id                 INT IDENTITY(1,1) CONSTRAINT pk_trabajador PRIMARY KEY,
    dni                CHAR(8)       NOT NULL CONSTRAINT uq_trabajador_dni UNIQUE,
    apellidos          NVARCHAR(100) NOT NULL,
    nombres            NVARCHAR(100) NOT NULL,
    cargo              NVARCHAR(120) NOT NULL,
    establecimiento    NVARCHAR(120) NOT NULL,
    regimen_laboral    NVARCHAR(30)  NOT NULL,           -- p. ej. D.L. 276
    dias_vacaciones    INT           NOT NULL CONSTRAINT df_trabajador_vac DEFAULT (30),
    activo             BIT           NOT NULL CONSTRAINT df_trabajador_activo DEFAULT (1)
);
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
