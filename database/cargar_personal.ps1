<#
  Carga el personal y sus catálogos (distrito, establecimiento, cargo, condición laboral,
  tipo de documento, género y profesión) desde el Excel de RR. HH. El Excel tiene datos personales: no lo suba al repositorio.

  Uso:  powershell -ExecutionPolicy Bypass -File database\cargar_personal.ps1 -Excel "C:\ruta\archivo.xlsx"

  Se puede repetir con un Excel actualizado: agrega lo nuevo y actualiza lo existente (por número de
  documento). No elimina a nadie. Todo se hace en una transacción: si algo falla, no cambia nada.
#>
param(
    [Parameter(Mandatory = $true)][string]$Excel,
    [string]$Servidor = 'localhost',
    [string]$Base = 'GestionPersonal'
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression

# Encabezado del Excel -> columna de la tabla temporal. Se busca por nombre, no por letra.
$columnas = [ordered]@{
    'ID Ubigeo'                 = 'ubigeo'
    'Nombre de Departamento'    = 'departamento'
    'Nombre de Provincia'       = 'provincia'
    'Nombre de Distrito'        = 'distrito'
    'Código Renaes'             = 'renaes'
    'Nombre de Establecimiento' = 'establecimiento'
    'Tipo Documento'            = 'tipo_documento'
    'Número de Documento'       = 'documento'
    'Nombres'                   = 'nombres'
    'Apellido Paterno'          = 'paterno'
    'Apellido Materno'          = 'materno'
    'Sexo'                      = 'genero'
    'Profesión 1'               = 'profesion'
    'ID Cargo'                  = 'cargo_codigo'
    'Cargo'                     = 'cargo'
    'Régimen Laboral'           = 'regimen'
    'Condición Laboral'         = 'condicion'
}
$opcionales = 'materno', 'profesion'

# ---------- Lectura del Excel (primera hoja) ----------
function Read-Parte($zip, [string]$nombre) {
    $entrada = $zip.GetEntry($nombre)
    if (-not $entrada) { return $null }
    $lector = New-Object System.IO.StreamReader($entrada.Open(), [Text.Encoding]::UTF8)
    try { $x = New-Object System.Xml.XmlDocument; $x.LoadXml($lector.ReadToEnd()); return , $x } finally { $lector.Dispose() }
}

$tabla = New-Object System.Data.DataTable
[void]$tabla.Columns.Add('fila', [int])
foreach ($c in $columnas.Values) { [void]$tabla.Columns.Add($c, [string]) }

# ReadWrite: permite leerlo aunque esté abierto en Excel (se usa la última versión guardada)
$archivo = [IO.File]::Open((Resolve-Path -LiteralPath $Excel).ProviderPath, 'Open', 'Read', 'ReadWrite')
$zip = New-Object IO.Compression.ZipArchive($archivo, [IO.Compression.ZipArchiveMode]::Read)
try {
    $textos = New-Object System.Collections.Generic.List[string]
    $xml = Read-Parte $zip 'xl/sharedStrings.xml'
    if ($xml) {
        foreach ($si in $xml.DocumentElement.ChildNodes) {
            $t = ''
            foreach ($n in $si.GetElementsByTagName('t')) { if ($n.ParentNode.LocalName -ne 'rPh') { $t += $n.InnerText } }
            $textos.Add($t)
        }
    }
    $libro = Read-Parte $zip 'xl/workbook.xml'
    $idHoja = $libro.GetElementsByTagName('sheet')[0].GetAttribute('id', 'http://schemas.openxmlformats.org/officeDocument/2006/relationships')
    $destino = (Read-Parte $zip 'xl/_rels/workbook.xml.rels').DocumentElement.ChildNodes |
        Where-Object { $_.GetAttribute('Id') -eq $idHoja } | ForEach-Object { $_.GetAttribute('Target') }
    $ruta = if ($destino.StartsWith('/')) { $destino.TrimStart('/') } else { "xl/$destino" }
    $hoja = Read-Parte $zip $ruta

    $porLetra = $null
    foreach ($fila in $hoja.GetElementsByTagName('row')) {
        $valores = @{}
        foreach ($celda in $fila.ChildNodes) {
            if ($celda.LocalName -ne 'c') { continue }
            $v = $celda['v']
            $texto = if ($celda.GetAttribute('t') -eq 'inlineStr') { $celda.InnerText }
                     elseif (-not $v) { '' }
                     elseif ($celda.GetAttribute('t') -eq 's') { $textos[[int]$v.InnerText] }
                     else { $v.InnerText }
            $texto = ($texto -replace '\s+', ' ').Trim()
            if ($texto) { $valores[($celda.GetAttribute('r') -replace '\d', '')] = $texto }
        }
        if ($valores.Count -eq 0) { continue }
        if (-not $porLetra) {
            # La primera fila con datos es el encabezado
            $porLetra = @{}
            foreach ($letra in $valores.Keys) {
                if ($columnas.Contains($valores[$letra])) { $porLetra[$letra] = $columnas[$valores[$letra]] }
            }
            $faltan = @($columnas.Keys | Where-Object { $porLetra.Values -notcontains $columnas[$_] })
            if ($faltan.Count) { throw "Al Excel le faltan estas columnas: $($faltan -join ', ')" }
            continue
        }
        $r = $tabla.NewRow()
        $r['fila'] = [int]$fila.GetAttribute('r')
        foreach ($letra in $porLetra.Keys) { if ($valores[$letra]) { $r[$porLetra[$letra]] = $valores[$letra] } }
        foreach ($c in $columnas.Values) {
            if ($opcionales -notcontains $c -and $r.IsNull($c)) { throw "Fila $($r['fila']) del Excel: falta el dato «$c»." }
        }
        $tabla.Rows.Add($r)
    }
} finally { $zip.Dispose(); $archivo.Dispose() }
if ($tabla.Rows.Count -eq 0) { throw 'El Excel no tiene filas de personal.' }

# ---------- Carga en SQL Server ----------
$sql = @'
SET NOCOUNT ON; SET XACT_ABORT ON;
BEGIN TRANSACTION;

MERGE dbo.distrito AS t
USING (SELECT DISTINCT ubigeo, distrito, provincia, departamento FROM #personal) AS s ON t.ubigeo = s.ubigeo
WHEN MATCHED THEN UPDATE SET nombre = s.distrito, provincia = s.provincia, departamento = s.departamento
WHEN NOT MATCHED THEN INSERT (ubigeo, nombre, provincia, departamento) VALUES (s.ubigeo, s.distrito, s.provincia, s.departamento);

MERGE dbo.establecimiento AS t
USING (SELECT DISTINCT p.renaes, p.establecimiento, d.id AS distrito_id
       FROM #personal p JOIN dbo.distrito d ON d.ubigeo = p.ubigeo) AS s ON t.codigo_renaes = s.renaes
WHEN MATCHED THEN UPDATE SET nombre = s.establecimiento, distrito_id = s.distrito_id
WHEN NOT MATCHED THEN INSERT (codigo_renaes, nombre, distrito_id) VALUES (s.renaes, s.establecimiento, s.distrito_id);

MERGE dbo.cargo AS t
USING (SELECT DISTINCT cargo_codigo, cargo FROM #personal) AS s ON t.codigo = s.cargo_codigo
WHEN MATCHED THEN UPDATE SET nombre = s.cargo
WHEN NOT MATCHED THEN INSERT (codigo, nombre) VALUES (s.cargo_codigo, s.cargo);

INSERT INTO dbo.condicion_laboral (nombre)
SELECT DISTINCT condicion FROM #personal p WHERE NOT EXISTS (SELECT 1 FROM dbo.condicion_laboral c WHERE c.nombre = p.condicion) ORDER BY condicion;

INSERT INTO dbo.tipo_documento (nombre)
SELECT DISTINCT tipo_documento FROM #personal p WHERE NOT EXISTS (SELECT 1 FROM dbo.tipo_documento d WHERE d.nombre = p.tipo_documento) ORDER BY tipo_documento;

INSERT INTO dbo.genero (nombre)
SELECT DISTINCT genero FROM #personal p WHERE NOT EXISTS (SELECT 1 FROM dbo.genero g WHERE g.nombre = p.genero) ORDER BY genero;

INSERT INTO dbo.profesion (nombre)
SELECT DISTINCT profesion FROM #personal p
WHERE profesion IS NOT NULL AND NOT EXISTS (SELECT 1 FROM dbo.profesion x WHERE x.nombre = p.profesion) ORDER BY profesion;

-- Un documento repetido se carga una sola vez, con los datos de su primera fila
MERGE dbo.trabajador AS t
USING (SELECT p.*, c.id AS cargo_id, e.id AS establecimiento_id, cl.id AS condicion_laboral_id, g.id AS genero_id, x.id AS profesion_id, d.id AS tipo_documento_id
       FROM (SELECT *, ROW_NUMBER() OVER (PARTITION BY documento ORDER BY fila) AS n FROM #personal) p
       JOIN dbo.cargo c ON c.codigo = p.cargo_codigo
       JOIN dbo.establecimiento e ON e.codigo_renaes = p.renaes
       JOIN dbo.condicion_laboral cl ON cl.nombre = p.condicion
       JOIN dbo.genero g ON g.nombre = p.genero
       JOIN dbo.tipo_documento d ON d.nombre = p.tipo_documento
       LEFT JOIN dbo.profesion x ON x.nombre = p.profesion
       WHERE p.n = 1) AS s ON t.dni = s.documento
WHEN MATCHED THEN UPDATE SET tipo_documento_id = s.tipo_documento_id, apellido_paterno = s.paterno, apellido_materno = s.materno,
    nombres = s.nombres, genero_id = s.genero_id, profesion_id = s.profesion_id, cargo_id = s.cargo_id,
    condicion_laboral_id = s.condicion_laboral_id, establecimiento_id = s.establecimiento_id, regimen_laboral = s.regimen
WHEN NOT MATCHED THEN INSERT (dni, tipo_documento_id, apellido_paterno, apellido_materno, nombres, genero_id, profesion_id, cargo_id,
                              condicion_laboral_id, establecimiento_id, regimen_laboral)
    VALUES (s.documento, s.tipo_documento_id, s.paterno, s.materno, s.nombres, s.genero_id, s.profesion_id, s.cargo_id,
            s.condicion_laboral_id, s.establecimiento_id, s.regimen);
COMMIT;

SELECT 'Distritos' AS tabla, COUNT(*) AS total FROM dbo.distrito
UNION ALL SELECT 'Establecimientos', COUNT(*) FROM dbo.establecimiento
UNION ALL SELECT 'Cargos', COUNT(*) FROM dbo.cargo
UNION ALL SELECT 'Condiciones laborales', COUNT(*) FROM dbo.condicion_laboral
UNION ALL SELECT 'Tipos de documento', COUNT(*) FROM dbo.tipo_documento
UNION ALL SELECT 'Géneros', COUNT(*) FROM dbo.genero
UNION ALL SELECT 'Profesiones', COUNT(*) FROM dbo.profesion
UNION ALL SELECT 'Trabajadores', COUNT(*) FROM dbo.trabajador;
'@

$con = New-Object System.Data.SqlClient.SqlConnection "Server=$Servidor;Database=$Base;Integrated Security=True;TrustServerCertificate=True"
$con.Open()
try {
    $cmd = $con.CreateCommand()
    $cmd.CommandText = 'CREATE TABLE #personal (fila INT NOT NULL, ' +
        (($columnas.Values | ForEach-Object { "$_ NVARCHAR(200) COLLATE DATABASE_DEFAULT NULL" }) -join ', ') + ')'
    [void]$cmd.ExecuteNonQuery()
    $copia = New-Object System.Data.SqlClient.SqlBulkCopy $con
    $copia.DestinationTableName = '#personal'
    $copia.WriteToServer($tabla)

    $cmd.CommandText = $sql
    $res = New-Object System.Data.DataTable
    $res.Load($cmd.ExecuteReader())
    $res | Format-Table -AutoSize | Out-String | Write-Output
} finally { $con.Dispose() }

$tabla.Rows | Group-Object documento | Where-Object Count -gt 1 | ForEach-Object {
    Write-Output "Documento repetido en las filas $(($_.Group | ForEach-Object { $_.fila }) -join ' y ') del Excel: se usó la primera."
}
