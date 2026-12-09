# Demo de avance — Inventario RRHH

**Duración sugerida:** 8 a 10 minutos  
**Estado que se demostrará:** base de datos v4.9 instalada y aplicación JavaFX en inicio técnico.

## Objetivo

Mostrar que el proyecto ya cuenta con una base de datos central, controlada y preparada para la aplicación de RRHH. Esta no es todavía una demostración de interfaz terminada: la interfaz comienza con la conexión JavaFX y el inicio de sesión empresarial.

## Mensaje de apertura

> El sistema ya protege el inventario desde la base de datos. Ninguna computadora puede alterar cantidades directamente: las operaciones autorizadas pasan por procedimientos que dejan movimiento en kardex y conservan el control de existencias. La siguiente etapa es convertir esos procesos en pantallas simples para el departamento.

## Preparación

1. Abrir MySQL en la base `inventario_recursos_humanos_in4av`.
2. Ejecutar el archivo de solo lectura `database/demo/01_demo_lectura_licenciado.sql`.
3. Tener abierto el repositorio y, si se desea explicar el avance Java, mostrar únicamente `config.example.properties` y `Db.java`. Nunca abrir `app.properties` ni mostrar contraseñas.

## Recorrido en vivo

### 1. Estado de la base — 1 minuto

Explicar el primer resultado:

- 18 tablas: información operativa del inventario, visitas, carnets y auditoría.
- 30 triggers: reglas automáticas que protegen los movimientos.
- 4 vistas: consultas de control.
- 18 procedimientos: única vía autorizada para procesos importantes.

Frase sugerida:

> Esta estructura ya está instalada en la base principal, no es una maqueta vacía.

### 2. Inventario inicial real — 2 minutos

Mostrar el registro `Mouse HP NEGRO` y el reporte mensual:

- saldo inicial: 0;
- entradas: 5;
- salidas: 0;
- saldo final: 5.

Frase sugerida:

> Esta fue una carga física real. El sistema no solo guarda la cantidad actual: conserva cómo llegó a esa cantidad mediante kardex.

### 3. Control y trazabilidad — 2 minutos

Mostrar que `v_control_stock` no devuelve diferencias.

Explicar que cada movimiento de material queda con fecha, responsable, motivo, stock anterior y stock posterior. Para visitas y carnets, la aplicación exigirá:

- responsable de turno, elegido de un catálogo activo;
- una responsable por visita;
- persona que imprimió cada carné;
- fecha, ID, nombre y apellidos de la persona atendida.

No crear visitas ni carnets ficticios en la base principal durante la demo.

### 4. Seguridad práctica — 2 minutos

Explicar sin mostrar contraseñas:

- Las compañeras usarán una cuenta empresarial compartida de operación.
- El nombre de la responsable de turno quedará registrado en cada proceso.
- El Licenciado y el desarrollador tendrán cuentas empresariales administrativas separadas.
- Las cuentas técnicas de MySQL no podrán actualizar tablas directamente; solo ejecutarán los procesos autorizados.

Frase sugerida:

> Esto evita que un error en una pantalla cambie el inventario sin dejar rastro. La aplicación solicita una operación y MySQL valida que sea permitida.

### 5. Inicio de la aplicación — 1 a 2 minutos

Mostrar, si se desea, estos dos archivos sin datos sensibles:

- `config.example.properties`: indica que cada computadora guarda su configuración local fuera de Git.
- `Db.java`: abre una conexión nueva para cada operación y el repositorio la cerrará automáticamente.

Explicar el flujo de la primera versión visual:

```text
Inicio de sesión empresarial
        ↓
Selección obligatoria de responsable de turno
        ↓
Menú según rol
        ↓
Registro de visitas, materiales y carnets
```

## Cierre propuesto

> La parte más delicada —que las cantidades, carnets y responsables se registren de forma consistente— ya está resuelta en la base de datos. Ahora construiremos las pantallas para que el equipo la use sin necesitar conocimientos técnicos.

## Decisiones que conviene pedir al Licenciado

1. ¿MySQL quedará en una computadora definida de la red interna o en un servidor institucional?
2. ¿Quiénes serán las primeras personas del catálogo de turno?
3. ¿Cuál será el usuario empresarial de operación y quién tendrá las cuentas de encargado y desarrollador?
4. ¿Autoriza iniciar con las pantallas de login, turno y registro de visitas/carnets?

## Lo que todavía no se debe prometer

- Login visual completo: está en desarrollo.
- Exportación final de Excel: la consulta de datos existe; falta construir la pantalla y el archivo.
- Compras, devoluciones y bienes patrimoniales: requieren sus procedimientos operativos antes de tener pantalla.
- Una prueba de seguridad absoluta: la responsabilidad por nombre es trazabilidad operativa dentro de una oficina de confianza.

