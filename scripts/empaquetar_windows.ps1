# ============================================================
# empaquetar_windows.ps1
# Genera una imagen de aplicacion con jpackage y, opcionalmente,
# un instalador MSI por usuario para Windows.
#
# Uso:
#   powershell -ExecutionPolicy Bypass -File scripts\empaquetar_windows.ps1
#   powershell -ExecutionPolicy Bypass -File scripts\empaquetar_windows.ps1 -Msi -WixPath C:\wix314
#
# Requisitos:
#   - JDK 21 con jpackage (JAVA_HOME o -JdkHome)
#   - Maven en PATH
#   - WiX Toolset 3.x (solo para -Msi)
#
# La configuracion de base de datos NO se incluye en el paquete.
# La app lee %USERPROFILE%\.inventario-rrhh\app.properties.
# ============================================================

[CmdletBinding()]
param(
    [string]$Version = "",
    [switch]$Msi,
    [switch]$SkipTests,
    [string]$JdkHome = $env:JAVA_HOME,
    [string]$WixPath = ""
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($root)) {
    $root = (Get-Location).Path
}
Set-Location $root

# La version por defecto se toma de pom.xml para que el JAR, la app-image,
# el MSI y la documentacion no se desalineen. -Version permite sobreescribirla.
if ([string]::IsNullOrWhiteSpace($Version)) {
    [xml]$pom = Get-Content (Join-Path $root "pom.xml")
    $Version = [string]$pom.project.version
    if ([string]::IsNullOrWhiteSpace($Version)) {
        throw "No se pudo leer la version desde pom.xml."
    }
}

# jpackage marca los ejecutables generados como solo lectura. Maven clean
# no puede borrarlos en Windows, asi que limpiamos esas salidas antes.
function Remove-GeneratedDirectory {
    param([string]$Path)
    if (-not (Test-Path $Path)) { return }
    Get-ChildItem -LiteralPath $Path -Recurse -Force -ErrorAction SilentlyContinue | ForEach-Object {
        if ($_.Attributes -band [System.IO.FileAttributes]::ReadOnly) {
            $_.Attributes = $_.Attributes -bxor [System.IO.FileAttributes]::ReadOnly
        }
    }
    Remove-Item -LiteralPath $Path -Recurse -Force
}

function Resolve-JdkHome {
    param([string]$Candidate)
    if (-not [string]::IsNullOrWhiteSpace($Candidate)) {
        $jpackage = Join-Path $Candidate "bin\jpackage.exe"
        if (Test-Path $jpackage) { return $Candidate }
    }
    $fallbacks = @(
        $env:JAVA_HOME,
        "C:\Program Files\Java\jdk-21"
    ) | Where-Object { -not [string]::IsNullOrWhiteSpace($_) }
    foreach ($item in $fallbacks) {
        if (Test-Path (Join-Path $item "bin\jpackage.exe")) { return $item }
    }
    return $null
}

$jdk = Resolve-JdkHome -Candidate $JdkHome
if (-not $jdk) {
    throw "No se encontro un JDK 21 con jpackage. Defina JAVA_HOME o use -JdkHome."
}
$jpackage = Join-Path $jdk "bin\jpackage.exe"

$mvn = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (-not $mvn) {
    $mvn = (Get-Command mvn -ErrorAction SilentlyContinue).Source
}
if (-not $mvn) {
    throw "Maven no esta en PATH."
}

Write-Host "== 1/4 Compilando con Maven =="
foreach ($generated in @("target\dist", "target\dist-msi", "target\jpackage-input", "target\jpackage")) {
    Remove-GeneratedDirectory (Join-Path $root $generated)
}
$mvnArgs = @("-B")
if ($SkipTests) { $mvnArgs += "-DskipTests" }
$mvnArgs += @("clean", "package")
& $mvn @mvnArgs
if ($LASTEXITCODE -ne 0) {
    throw "mvn clean package fallo con codigo $LASTEXITCODE"
}

$appJar = Get-ChildItem (Join-Path $root "target") -Filter "inventario-rrhh-*.jar" |
    Where-Object { $_.Name -notmatch '-(sources|javadoc)\.jar$' } |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if (-not $appJar) {
    throw "No se encontro el jar de la aplicacion en target."
}

$lib = Join-Path $root "target\lib"
if (-not (Test-Path $lib)) {
    throw "No se encontro target\lib. Revise el pom.xml."
}

Write-Host "== 2/4 Preparando entrada de jpackage =="
$stage = Join-Path $root "target\jpackage-input"
Remove-GeneratedDirectory $stage
New-Item -ItemType Directory -Path $stage | Out-Null
Copy-Item -LiteralPath $appJar.FullName -Destination $stage
Get-ChildItem -LiteralPath $lib -Filter "*.jar" |
    Where-Object { $_.Name -notmatch '^javafx-[a-z]+-[0-9]+(\.[0-9]+)*\.jar$' } |
    ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination $stage }

$icon = $null
$iconSource = Join-Path $root "src\main\resources\org\gbarillas\inventariorrhh\images\escudo_congreso.png"
if (Test-Path $iconSource) {
    try {
        Add-Type -AssemblyName System.Drawing
        $iconDir = Join-Path $root "target\jpackage"
        New-Item -ItemType Directory -Path $iconDir -Force | Out-Null
        $icon = Join-Path $iconDir "InventarioRRHH.ico"
        $image = [System.Drawing.Image]::FromFile($iconSource)
        try {
            $bitmap = New-Object System.Drawing.Bitmap 256, 256
            try {
                $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
                try {
                    $graphics.Clear([System.Drawing.Color]::Transparent)
                    $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
                    $scale = [Math]::Min(256.0 / $image.Width, 256.0 / $image.Height)
                    $width = [int]($image.Width * $scale)
                    $height = [int]($image.Height * $scale)
                    $x = [int]((256 - $width) / 2)
                    $y = [int]((256 - $height) / 2)
                    $graphics.DrawImage($image, $x, $y, $width, $height)
                } finally {
                    $graphics.Dispose()
                }
                $iconHandle = [System.Drawing.Icon]::FromHandle($bitmap.GetHicon())
                try {
                    $stream = [System.IO.File]::Create($icon)
                    try { $iconHandle.Save($stream) } finally { $stream.Dispose() }
                } finally {
                    $iconHandle.Dispose()
                }
            } finally {
                $bitmap.Dispose()
            }
        } finally {
            $image.Dispose()
        }
    } catch {
        Write-Warning "No se pudo generar el icono; se usara el icono por defecto. Detalle: $($_.Exception.Message)"
        $icon = $null
    }
}

Write-Host "== 3/4 Generando app-image =="
$dist = Join-Path $root "target\dist"
Remove-GeneratedDirectory $dist

$commonArgs = @(
    "--input", $stage,
    "--main-jar", $appJar.Name,
    "--main-class", "org.gbarillas.inventariorrhh.Launcher",
    "--name", "InventarioRRHH",
    "--app-version", $Version,
    "--vendor", "Congreso de la Republica de Guatemala",
    "--description", "Inventario y control de materiales - RRHH",
    "--java-options", "-Dfile.encoding=UTF-8"
)
if ($icon) { $commonArgs += @("--icon", $icon) }

& $jpackage @commonArgs --type app-image --dest $dist
if ($LASTEXITCODE -ne 0) {
    throw "jpackage app-image fallo con codigo $LASTEXITCODE"
}
$appImageExe = Join-Path $dist "InventarioRRHH\InventarioRRHH.exe"
if (-not (Test-Path $appImageExe)) {
    throw "jpackage no genero el ejecutable esperado: $appImageExe"
}

$msiFile = $null
if ($Msi) {
    Write-Host "== 4/4 Generando MSI =="
    $wix = $WixPath
    if ([string]::IsNullOrWhiteSpace($wix)) {
        $candle = Get-Command candle.exe -ErrorAction SilentlyContinue
        if ($candle) { $wix = Split-Path -Parent $candle.Source }
    }
    if ([string]::IsNullOrWhiteSpace($wix)) { $wix = $env:WIX }
    if (-not $wix -or
        -not (Test-Path (Join-Path $wix "candle.exe")) -or
        -not (Test-Path (Join-Path $wix "light.exe"))) {
        throw "WiX 3.x no encontrado. Instale WiX 3.14, agreguelo al PATH o use -WixPath."
    }
    $env:PATH = "$wix;$env:PATH"

    $msiDist = Join-Path $root "target\dist-msi"
    Remove-GeneratedDirectory $msiDist
    $msiArgs = @(
        "--type", "msi",
        "--dest", $msiDist,
        "--win-shortcut",
        "--win-menu",
        "--win-menu-group", "Inventario RRHH",
        "--win-dir-chooser",
        "--win-per-user-install",
        "--win-upgrade-uuid", "b1a7c9e0-2f4a-4c5b-9d6e-7a8b9c0d1e2f"
    )
    & $jpackage @commonArgs @msiArgs
    if ($LASTEXITCODE -ne 0) {
        throw "jpackage msi fallo con codigo $LASTEXITCODE"
    }
    $msiFile = Get-ChildItem $msiDist -Filter "*.msi" | Select-Object -First 1
    if (-not $msiFile) {
        throw "jpackage no genero ningun MSI en $msiDist"
    }
} else {
    Write-Host "== 4/4 MSI omitido (use -Msi para generarlo) =="
}

Write-Host ""
Write-Host "Listo."
Write-Host "App image: $appImageExe"
if ($msiFile) {
    Write-Host "MSI:       $($msiFile.FullName)"
}
Write-Host "Config:    %USERPROFILE%\.inventario-rrhh\app.properties"
