# v4.1 — Firma escaneada y un usuario por persona

Cambios al modelo v4 **antes** de escribir los procedimientos (Entrega 3), para no rehacerlos después.

## 1. Qué cambió

| # | Cambio | Dónde |
|---|---|---|
| F1 | `usuarios.id_persona`: cada usuario del sistema se liga a su ficha de `personal_atencion`. Único (una persona, un usuario) y opcional (`NULL` para una cuenta que no sea de una persona). | `usuarios` |
| F2 | `visita_documento`: la foto escaneada del comprobante firmado de cada visita, guardada **dentro de MySQL**. Inmutable: una firma equivocada se corrige subiendo otra imagen; la vigente es la más reciente de esa visita. | tabla nueva + 2 triggers |
| F2b | Vista `v_visitas_pendientes_firma`: visitas que todavía no tienen comprobante. | `05_vistas.sql` |

Resultado: **16 tablas, 23 triggers, 4 vistas** (antes 15, 21 y 3).

## 2. Por qué así

- **Imagen en MySQL y no en una carpeta compartida.** Un solo respaldo (`mysqldump`) cubre datos y firmas; no hay rutas que se rompan si se mueve una carpeta; los permisos de acceso son los mismos de la base. Con pocos usuarios el volumen es manejable: con la compresión de referencia (JPEG de 1600 px de lado mayor, calidad ~80, unos 200–400 KB), 20 visitas al día serían alrededor de 1.5 GB al año. Es una estimación: depende de tu volumen real.
- **Tabla aparte.** `visitas` se consulta mucho y la imagen pesa; separarla mantiene rápidas las consultas. **Regla para la app: nunca `select *` sobre `visita_documento`**; pedir los metadatos y traer `imagen` solo al mostrarla.
- **Reglas en la base.** Solo PNG o JPEG; máximo 2 MB; el tamaño declarado debe ser el real; el hash SHA-256 debe tener 64 caracteres hexadecimales; y los primeros bytes deben ser los de un PNG o un JPEG de verdad (no basta cambiar la extensión). La app calcula el hash y comprime; la base solo rechaza lo inválido.
- **`id_persona` en `usuarios` opcional.** Así la cuenta de desarrollador o de servicio no necesita una ficha. Las tablas de movimientos conservan `id_usuario` e `id_persona`; el procedimiento tomará la persona del usuario que inició sesión.
- **Privacidad.** La firma de un empleado es un dato personal. Queda dentro de la base y de sus respaldos: los respaldos deben guardarse con el mismo cuidado que la base.

## 3. Cómo se aplica

**Base nueva** (o la base de prueba): los scripts `01` a `06` ya traen la v4.1.

**Base v4 ya cargada** (la tuya): `database/cambios/v4_1_firma_y_usuario_persona.sql`. Solo agrega; no borra ni cambia datos existentes. Se ejecuta **una sola vez** (si se repite, falla con 1060 o 1050 y no pasa nada). Antes, hacer respaldo:

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" -u root -p --routines --triggers --default-character-set=utf8mb4 --result-file="$HOME\Desktop\respaldo_antes_v4_1.sql" inventario_recursos_humanos_in4av
```
(`--result-file` y no `>`: en Windows PowerShell, `>` guarda el archivo en UTF-16 y el respaldo queda ilegible para MySQL.)

## 4. Pruebas

- `pruebas/pruebas_integridad.sql`: las 26 de la v4. No se modifica y debe seguir pasando (mismos 15 errores).
- `pruebas/pruebas_v4_1.sql`: 16 pruebas nuevas; **8 deben dar error** (1062, 1452, cuatro 3819 y dos 1644) y al final deben verse 16 tablas, 23 triggers y 4 vistas.

Se corren siempre en una base desechable (`inventario_rrhh_prueba`), nunca en la real.

## 5. Impacto en lo que sigue

- **Entrega 3:** se agregan `sp_adjuntar_comprobante` (recibe la imagen ya comprimida, la guarda y devuelve el id) y la lectura del comprobante vigente de una visita. El resto de procedimientos no cambia.
- **Aplicación Java:** comprimir y redimensionar antes de guardar (`javax.imageio`), calcular el SHA-256, guardar con `setBinaryStream`, y mostrar la lista de "visitas pendientes de firma" desde la vista.
- **`max_allowed_packet`:** el valor por defecto de MySQL 8.0 alcanza de sobra para imágenes de 2 MB.

## 6. Lo que no cambia

La carga de bienes, los triggers de v4, los permisos (salvo que `usuarios.id_persona` ahora es una columna editable) y la estrategia de migración. No se tocó el código de barras de los bienes ni el calendario: quedan para después.
