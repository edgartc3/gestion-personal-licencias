/* =========================================================================
   Script 02: datos iniciales (tipos de registro).
   El personal se carga del Excel de RR. HH. con cargar_personal.ps1.
   El usuario para iniciar sesión lo crea el backend al arrancar
   (ver app.usuario-inicial.* en backend/src/main/resources/application.properties).
   Ejecutar con:  sqlcmd -S localhost -E -C -i 02_datos_iniciales.sql
   ========================================================================= */
USE GestionPersonal;
GO
SET NOCOUNT ON;

/* ---------- Tipos de registro ---------- */
MERGE dbo.tipo_registro AS t
USING (VALUES
 ( 1, 'ENFERMEDAD',           N'Licencia por enfermedad',            N'Lic. por enfermedad',   '#D64545',  1),
 ( 2, 'ASUNTOS_PERSONALES',   N'Licencia por asuntos personales',    N'Asuntos personales',    '#E08A1E',  2),
 ( 3, 'MOTIVOS_PARTICULARES', N'Licencia por motivos particulares',  N'Motivos particulares',  '#CC3366',  3),
 ( 4, 'GRAVIDEZ',             N'Licencia por gravidez',              N'Lic. por gravidez',     '#9B59B6',  4),
 ( 5, 'FALTAS',               N'Faltas injustificadas',              N'Falta injustificada',   '#363636',  5),
 ( 6, 'VACACIONES',           N'Vacaciones',                         N'Vacaciones',            '#2986E2',  6),
 ( 7, 'CAPACITACION',         N'Licencia por capacitación',          N'Capacitación',          '#2E8B57',  7),
 ( 8, 'MISION_OFICIAL',       N'Viaje por misión oficial',           N'Misión oficial',        '#3A97AB',  8),
 ( 9, 'COMPENSACION',         N'Compensación de horas extras',       N'Compensación HE',       '#6B7A2A',  9),
 (10, 'OTROS',                N'Otros',                              N'Otros',                 '#8A96A3', 10),
 (11, 'SIN_GOCE_HABER',       N'Licencia sin goce de haberes',       N'Sin goce de haberes',   '#8B5E3C', 11)
) AS s (id, codigo, nombre, nombre_corto, color, orden)
ON t.id = s.id
WHEN MATCHED THEN UPDATE SET codigo = s.codigo, nombre = s.nombre, nombre_corto = s.nombre_corto, color = s.color, orden = s.orden
WHEN NOT MATCHED THEN INSERT (id, codigo, nombre, nombre_corto, color, orden)
                      VALUES (s.id, s.codigo, s.nombre, s.nombre_corto, s.color, s.orden);
GO
