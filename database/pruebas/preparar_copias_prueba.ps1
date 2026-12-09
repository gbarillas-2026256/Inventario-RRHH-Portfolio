# ============================================================
# preparar_copias_prueba.ps1
# Genera database\prueba\ con copias de los scripts que la regresion necesita, apuntando a la base
# desechable inventario_rrhh_prueba y a roles de prueba (rol_prueba_inv_*). Asi la regresion nunca toca
# la base real ni los roles reales. La carpeta prueba\ esta en .gitignore: se regenera con este script.
# Ejecutar desde cualquier carpeta:   powershell -File database\pruebas\preparar_copias_prueba.ps1
# ============================================================
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot          # carpeta database
$destino = Join-Path $raiz 'prueba'
New-Item -ItemType Directory -Force $destino | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding $false

# El orden importa: los roles largos antes que los cortos.
$reemplazos = [ordered]@{
    'inventario_recursos_humanos_in4av' = 'inventario_rrhh_prueba'
    'rol_inventario_administracion'     = 'rol_prueba_inv_administracion'
    'rol_inventario_operacion'          = 'rol_prueba_inv_operacion'
}
$archivos = @(
    '01_crear_bd.sql', '02_tablas.sql', '03_relaciones_indices_restricciones.sql',
    '04_triggers_integridad.sql', '05_vistas.sql', '07_permisos_plantilla.sql',
    'cambios\v5_2_endurecimiento_permisos_y_clave.sql'
)
foreach ($rel in $archivos) {
    $txt = [System.IO.File]::ReadAllText((Join-Path $raiz $rel), $utf8)
    foreach ($k in $reemplazos.Keys) { $txt = $txt.Replace($k, $reemplazos[$k]) }
    $nombre = Split-Path -Leaf $rel
    # Control: no debe sobrevivir ninguna referencia a la base real ni a los roles reales (sin distinguir mayusculas).
    if ($txt -match '(?i)inventario_recursos_humanos_in4av|rol_inventario_') {
        throw "La copia de $nombre todavia referencia la base o los roles reales. No se genera."
    }
    [System.IO.File]::WriteAllText((Join-Path $destino $nombre), $txt, $utf8)
}
Write-Host "Copias de prueba generadas en $destino"
