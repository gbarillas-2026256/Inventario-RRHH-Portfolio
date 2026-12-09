-- ============================================================
-- v5_11_usuario_tester.sql
-- Modo de prueba: persona y cuenta de demostracion.
--
-- La cuenta historica Tester_TxT se crea DESHABILITADA y sin un hash
-- real. v5_12 consolida la desactivacion en instalaciones existentes.
-- Para una demo local se debe provisionar una cuenta nueva cuyo usuario
-- empiece con 'Tester'; la clave se define en ese momento y no se
-- versiona en el repositorio.
--
--   - Cuenta de aplicacion: usuarios.usuario = 'Tester_TxT' con rol
--     DESARROLLADOR y activo = false, eliminado = true. No puede iniciar
--     sesion ni reactivarse por una reejecucion de esta migracion.
--   - La aplicacion detecta los usuarios cuyo nombre empieza con
--     'Tester' y activa el modo enmascarado: listas vacias y valores
--     numericos/monetarios como **** / Q ****.
--   - No se crea usuario MySQL ni rol tecnico para la cuenta. La
--     aplicacion usa la cuenta tecnica y filtra los datos antes de
--     mostrarlos; un usuario MySQL directo podria saltarse ese
--     filtrado y consultar la base sin restricciones.
--
-- Script idempotente: se puede ejecutar varias veces sobre la misma
-- base sin duplicar filas y sin reactivar cuentas existentes.
-- ============================================================

insert into personal_atencion (nombre_completo, activo)
select 'Tester de Prueba RRHH', true
where not exists (
    select 1
    from personal_atencion
    where nombre_completo = 'Tester de Prueba RRHH'
);

set @id_persona_tester := (
    select id_persona
    from personal_atencion
    where nombre_completo = 'Tester de Prueba RRHH'
    order by id_persona
    limit 1
);

-- Solo inserta si la cuenta no existe. Nunca modifica una cuenta existente:
-- una reejecucion no puede reactivarla ni reescalar sus privilegios.
insert into usuarios (usuario, password_hash, nombre_completo, id_persona, rol, activo, eliminado)
select 'Tester_TxT',
       '__HASH_BCRYPT_DEMO__',
       'Tester de Prueba RRHH',
       @id_persona_tester,
       'DESARROLLADOR',
       false,
       true
where not exists (
    select 1 from usuarios where usuario = 'Tester_TxT'
);

-- Retirar el acceso directo a MySQL que creaban versiones anteriores
-- de esta migracion. La cuenta de aplicacion no lo necesita y permitiria
-- consultar datos sin pasar por el filtro de la aplicacion.
drop user if exists 'Tester_TxT'@'localhost';
drop role if exists 'rol_inventario_tester';
