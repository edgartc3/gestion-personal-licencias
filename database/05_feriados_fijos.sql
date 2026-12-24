/* =========================================================================
   Script 05: plantilla de feriados nacionales fijos del Perú.
   Las tablas se crean en 01_esquema.sql (se puede volver a ejecutar).
   Jueves y Viernes Santo no van aquí: cambian de fecha y se agregan en cada año.
   Solo carga la plantilla si está vacía, para respetar los cambios del usuario.
   Ejecutar con:  sqlcmd -S localhost -E -C -b -f 65001 -i 05_feriados_fijos.sql
   ========================================================================= */
USE GestionPersonal;
GO
SET NOCOUNT ON;

IF NOT EXISTS (SELECT 1 FROM dbo.feriado_fijo)
INSERT INTO dbo.feriado_fijo (mes, dia, nombre) VALUES
    ( 1,  1, N'Año Nuevo'),
    ( 5,  1, N'Día del Trabajo'),
    ( 6,  7, N'Batalla de Arica y Día de la Bandera'),
    ( 6, 29, N'San Pedro y San Pablo'),
    ( 7, 23, N'Día de la Fuerza Aérea del Perú'),
    ( 7, 28, N'Fiestas Patrias'),
    ( 7, 29, N'Fiestas Patrias'),
    ( 8,  6, N'Batalla de Junín'),
    ( 8, 30, N'Santa Rosa de Lima'),
    (10,  8, N'Combate de Angamos'),
    (11,  1, N'Día de Todos los Santos'),
    (12,  8, N'Inmaculada Concepción'),
    (12,  9, N'Batalla de Ayacucho'),
    (12, 25, N'Navidad');
GO
