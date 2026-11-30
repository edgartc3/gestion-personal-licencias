/* =========================================================================
   Script 03: vacaciones ganadas pendientes de 2024, 2025 y 2026
   para 5 trabajadores de ejemplo.
   En 2026 se descuentan las vacaciones ya registradas en dbo.registro
   (María Elena: 12 días; Lidia: 1 día).
   Ejecutar con:  sqlcmd -S localhost -E -C -f 65001 -i 03_vacaciones_ganadas.sql
   ========================================================================= */
USE GestionPersonal;
GO
SET NOCOUNT ON;

DECLARE @usuario INT = (SELECT TOP 1 id FROM dbo.usuario ORDER BY id);

MERGE dbo.vacacion_ganada AS t
USING (
    SELECT tr.id AS trabajador_id, s.anio, s.dias, s.documento
    FROM (VALUES
     ('45871236', 2024,  8, N'Rol de vacaciones 2024'),
     ('45871236', 2025, 15, N'Rol de vacaciones 2025'),
     ('45871236', 2026, 18, N'Rol de vacaciones 2026'),
     ('41230987', 2024,  5, N'Rol de vacaciones 2024'),
     ('41230987', 2025, 30, N'Rol de vacaciones 2025'),
     ('41230987', 2026, 30, N'Rol de vacaciones 2026'),
     ('70125488', 2024, 10, N'Rol de vacaciones 2024'),
     ('70125488', 2025, 20, N'Rol de vacaciones 2025'),
     ('70125488', 2026, 30, N'Rol de vacaciones 2026'),
     ('46698120', 2024, 15, N'Rol de vacaciones 2024'),
     ('46698120', 2025, 30, N'Rol de vacaciones 2025'),
     ('46698120', 2026, 30, N'Rol de vacaciones 2026'),
     ('28301455', 2024,  3, N'Rol de vacaciones 2024'),
     ('28301455', 2025, 12, N'Rol de vacaciones 2025'),
     ('28301455', 2026, 29, N'Rol de vacaciones 2026')
    ) AS s (dni, anio, dias, documento)
    JOIN dbo.trabajador tr ON tr.dni = s.dni
) AS s
ON t.trabajador_id = s.trabajador_id AND t.anio = s.anio
WHEN NOT MATCHED THEN
    INSERT (trabajador_id, anio, dias, estado, periodo_desde, periodo_hasta, documento, observacion, creado_por)
    VALUES (s.trabajador_id, s.anio, s.dias, 1,
            DATEFROMPARTS(s.anio, 1, 1), DATEFROMPARTS(s.anio, 12, 31),
            s.documento, N'Días pendientes de goce', @usuario);
GO
