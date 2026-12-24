/* =========================================================================
   Script 00: SOLO para bases creadas antes de separar los apellidos y crear los
   catálogos de personal (cargo, condición laboral, género, profesión,
   establecimiento y distrito). En una base nueva no hace falta.
   ATENCIÓN: elimina todos los trabajadores, sus registros y sus vacaciones ganadas
   (eran datos de prueba). Conserva usuarios, tipos de registro y feriados.
   Haga antes una copia de seguridad. Después ejecute 01_esquema.sql y cargar_personal.ps1.
   Ejecutar con:  sqlcmd -S localhost -E -C -b -f 65001 -i 00_migrar_personal.sql
   ========================================================================= */
USE GestionPersonal;
GO
SET NOCOUNT ON;
SET XACT_ABORT ON;

-- La columna apellidos solo existe en el esquema anterior: si ya se migró, no hace nada
IF COL_LENGTH(N'dbo.trabajador', N'apellidos') IS NOT NULL
BEGIN
    BEGIN TRANSACTION;
    DROP TABLE IF EXISTS dbo.vacacion_uso;
    DROP TABLE dbo.registro;
    -- Según la antigüedad de la base, la tabla se llama vacacion_ganada o vacacion
    DROP TABLE IF EXISTS dbo.vacacion_ganada;
    DROP TABLE IF EXISTS dbo.vacacion;
    DROP TABLE dbo.trabajador;
    COMMIT;
    PRINT N'Tablas anteriores eliminadas. Ejecute ahora 01_esquema.sql.';
END
ELSE
    PRINT N'La base ya tiene el esquema nuevo: no se hizo ningún cambio.';
GO
