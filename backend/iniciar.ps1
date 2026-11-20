# Compila y arranca el backend con el JDK 21 (el comando "java" del sistema apunta a Java 8).
# Uso:  powershell -ExecutionPolicy Bypass -File backend\iniciar.ps1
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\javac.exe")) {
    $jdk = Get-ChildItem 'C:\Program Files\Java' -Directory -Filter 'jdk-21*' | Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw 'No se encontró un JDK 21 en C:\Program Files\Java. Instálalo o define JAVA_HOME.' }
    $env:JAVA_HOME = $jdk.FullName
}
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

# Carpeta para los sockets internos de Java (evita el error "Unable to establish loopback connection")
New-Item -ItemType Directory -Force "$PSScriptRoot\target\tmp" | Out-Null

.\mvnw.cmd -q -DskipTests package
& "$env:JAVA_HOME\bin\java.exe" "-Djava.library.path=$PSScriptRoot\target\native" "-Djdk.net.unixdomain.tmpdir=$PSScriptRoot\target\tmp" -jar target\gestion-personal-0.0.1-SNAPSHOT.jar
