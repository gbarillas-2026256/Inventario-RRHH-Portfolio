# Dónde vivirá la base de datos — explicación para el Licenciado

## Decisión recomendada

Si dos o más computadoras de Base de Datos usarán el sistema, la base debe vivir en **una computadora definida del departamento o en un servidor institucional interno**. Cada computadora tendrá el mismo ejecutable, pero todas consultarán la misma base central por la red interna.

El ejecutable `.exe` no contiene ni reemplaza a la base de datos. Es la aplicación que muestra pantallas y envía operaciones; si cada computadora guardara una base local, existirían inventarios separados y una entrega registrada por Lucy no aparecería para Angie.

```text
PC de Lucy ─┐
PC de Angie ├── Ejecutable JavaFX ── red interna ── MySQL central
PC Lic.     ┘                                      └─ Inventario, kardex, usuarios y reportes
```

## Cómo funcionará para el personal

1. Cada persona abre el mismo `.exe` en su computadora autorizada.
2. Inicia sesión con su cuenta individual y contraseña.
3. La aplicación consulta MySQL central y registra su `id_usuario` y su persona automáticamente.
4. Las demás computadoras ven el movimiento nuevo al consultar la misma base.

La aplicación no necesita instalar MySQL en cada computadora de trabajo. Solo la computadora definida como servidor tendrá MySQL; las demás tendrán el `.exe` y un archivo de configuración local.

## Opción recomendada: red interna de Base de Datos

| Elemento | Decisión recomendada |
|---|---|
| Dónde vive MySQL | Una PC fija del departamento o servidor institucional, encendido durante la jornada. |
| Dónde vive el `.exe` | Cada PC autorizada de Base de Datos. |
| Acceso | Solo red interna; nunca abrir el puerto de MySQL hacia Internet. |
| Base compartida | Una sola: `inventario_recursos_humanos_in4av`. |
| Cuentas MySQL técnicas | Operación en PCs operativas; administración solo en la PC del Licenciado o desarrollador. |
| Usuarios visibles | Cuentas individuales de Lucy, Angie, etc., gestionadas por la aplicación. |
| Respaldos | Copia diaria automática desde el equipo servidor hacia ubicación institucional aprobada y prueba periódica de restauración. |

## Qué se instala en cada equipo

### Computadora servidor

- MySQL Server.
- Base `inventario_recursos_humanos_in4av`.
- Servicio de respaldo.
- Firewall limitado a las direcciones de las PCs aprobadas.
- El `.exe` puede estar instalado también, pero no es obligatorio para que MySQL funcione.

### Computadoras de operación

- Solo el `.exe` de Inventario RRHH.
- Un archivo privado `C:\Users\<usuario>\.inventario-rrhh\app.properties`.
- La cuenta técnica `inventario_operacion`, con permisos mínimos.

### Computadora del Licenciado y del desarrollador

- El `.exe`.
- Configuración técnica administrativa, separada de la operativa.
- Acceso a usuarios, catálogo y otros procesos administrativos mediante procedimientos; nunca escritura directa de tablas.

## Seguridad que sí aplicaremos antes de distribuir

1. La cuenta técnica MySQL no será `root` y no estará en Git ni dentro del `.exe`.
2. El servidor limitará las cuentas MySQL a las PCs aprobadas, no a cualquier equipo.
3. Las cuentas individuales de aplicación usarán BCrypt con costo 12 o mayor.
4. MySQL aceptará tráfico solo desde la LAN; si alguna vez se necesita conexión externa, se usará VPN o una API, no el puerto 3306 expuesto.
5. Se configurará TLS (`sslMode=VERIFY_CA`) con la CA del servidor en un truststore propio de la app, `db.trustStore` (ver pasos en `docs/SEGURIDAD_Y_PERMISOS.md`) y timeouts de red (`connectTimeout=5000`, `socketTimeout=30000`, sin `autoReconnect=true`) antes de despliegue multi-PC.
6. Se mantendrán respaldos y se probará que al menos uno puede restaurarse.

MySQL identifica una cuenta tanto por usuario como por equipo de origen, lo que permite limitar desde qué PC se conecta cada cuenta técnica. [Documentación oficial](https://dev.mysql.com/doc/refman/8.0/en/access-control.html) MySQL también admite TLS y puede exigir transporte seguro para impedir que el tráfico de red se lea sin autorización. [Configuración oficial de conexiones cifradas](https://dev.mysql.com/doc/refman/8.0/en/using-encrypted-connections.html)

## Qué no haremos

- No habrá una base distinta dentro de cada `.exe`.
- No habrá cuentas `root` en la aplicación.
- No se expondrá MySQL a Internet para “hacerlo funcionar desde fuera”.
- No se copiarán contraseñas en USB, Git, ZIP, código Java o capturas.

## Decisiones pendientes del área

1. Designar el equipo servidor y una persona responsable de mantenerlo encendido y respaldado.
2. Confirmar las PCs autorizadas y su dirección de red para restringir el acceso.
3. Definir la ubicación institucional del respaldo diario.
4. Confirmar cuándo se implementará TLS y la instalación final de MySQL en red.

Mientras se toma esta decisión, se puede desarrollar y probar JavaFX contra MySQL local en la laptop de desarrollo. El cambio a servidor interno será solo de configuración (`db.host`); las pantallas, procedimientos y datos seguirán siendo los mismos.

