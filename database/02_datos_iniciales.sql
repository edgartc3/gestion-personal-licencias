/* =========================================================================
   Script 02: datos iniciales (tipos de registro, trabajadores de ejemplo
   y registros de María Elena Quispe tomados del diseño de Figma).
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
 (10, 'OTROS',                N'Otros',                              N'Otros',                 '#8A96A3', 10)
) AS s (id, codigo, nombre, nombre_corto, color, orden)
ON t.id = s.id
WHEN MATCHED THEN UPDATE SET codigo = s.codigo, nombre = s.nombre, nombre_corto = s.nombre_corto, color = s.color, orden = s.orden
WHEN NOT MATCHED THEN INSERT (id, codigo, nombre, nombre_corto, color, orden)
                      VALUES (s.id, s.codigo, s.nombre, s.nombre_corto, s.color, s.orden);

/* ---------- Trabajadores de ejemplo ---------- */
MERGE dbo.trabajador AS t
USING (VALUES
 ('45871236', N'QUISPE HUAMÁN',    N'María Elena',   N'Licenciada en Enfermería', N'C.S. Carmen Alto',   N'D.L. 276'),
 ('41230987', N'QUISPE ÑAHUI',     N'Carlos Alberto',N'Médico Cirujano',          N'H.R. de Ayacucho',   N'D.L. 1057'),
 ('70125488', N'QUISPE PALOMINO',  N'Rosa Luz',      N'Obstetra',                 N'C.S. San Juan Bautista', N'D.L. 276'),
 ('46698120', N'QUISPE YUPANQUI',  N'Juan Pablo',    N'Técnico en Farmacia',      N'P.S. Mollepata',     N'D.L. 1057'),
 ('28301455', N'QUISPE CCORAHUA',  N'Lidia',         N'Técnica en Enfermería',    N'C.S. Carmen Alto',   N'D.L. 276'),
 ('43378902', N'QUISPE ROJAS',     N'Fredy Edwin',   N'Chofer',                   N'Sede Administrativa',N'D.L. 728'),
 ('42015566', N'HUAMÁN CÁRDENAS',  N'Pedro Luis',    N'Biólogo',                  N'Laboratorio Referencial', N'D.L. 276'),
 ('40998712', N'RAMOS GUTIÉRREZ',  N'Juana',         N'Asistente Administrativo', N'Sede Administrativa',N'D.L. 1057')
) AS s (dni, apellidos, nombres, cargo, establecimiento, regimen_laboral)
ON t.dni = s.dni
WHEN NOT MATCHED THEN INSERT (dni, apellidos, nombres, cargo, establecimiento, regimen_laboral)
                      VALUES (s.dni, s.apellidos, s.nombres, s.cargo, s.establecimiento, s.regimen_laboral);

/* ---------- Registros 2026 de María Elena Quispe (del diseño) ---------- */
DECLARE @maria INT = (SELECT id FROM dbo.trabajador WHERE dni = '45871236');

IF NOT EXISTS (SELECT 1 FROM dbo.registro WHERE trabajador_id = @maria)
INSERT INTO dbo.registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta, documento) VALUES
 (@maria, 1, '2026-11-12', '2026-11-13', N'CITT N° 0834-2026'),
 (@maria, 1, '2026-08-14', '2026-08-16', N'CITT N° 0512-2026'),
 (@maria, 2, '2026-09-22', '2026-09-22', N'Papeleta N° 1187'),
 (@maria, 2, '2026-06-03', '2026-06-03', N'Papeleta N° 0764'),
 (@maria, 3, '2026-10-15', '2026-10-17', N'Res. Adm. N° 301-2026'),
 (@maria, 5, '2026-03-10', '2026-03-10', N'Informe N° 045-2026-UP'),
 (@maria, 6, '2026-11-02', '2026-11-06', N'Res. Dir. N° 245-2026'),
 (@maria, 6, '2026-07-20', '2026-07-24', N'Res. Dir. N° 162-2026'),
 (@maria, 6, '2026-04-06', '2026-04-07', N'Res. Dir. N° 078-2026'),
 (@maria, 7, '2026-11-18', '2026-11-19', N'Memo N° 112-2026 – DIRESA'),
 (@maria, 7, '2026-05-09', '2026-05-10', N'Memo N° 058-2026'),
 (@maria, 8, '2026-11-24', '2026-11-25', N'Planilla de viáticos N° 0391'),
 (@maria, 9, '2026-11-27', '2026-11-27', N'Papeleta N° 1342');
GO
