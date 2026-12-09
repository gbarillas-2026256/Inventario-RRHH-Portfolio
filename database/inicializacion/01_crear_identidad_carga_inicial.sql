-- ============================================================
-- Uso unico y exclusivo para una base nueva sin usuarios ni
-- personas de atencion. Crea la identidad de auditoria que
-- registra la carga inicial de catalogo.
-- La cuenta no tiene una contrasena conocida ni debe usarse para
-- iniciar sesion. Al crear usuarios reales, desactivarla.
-- ============================================================
use inventario_recursos_humanos_in4av;

drop procedure if exists sp_bootstrap_carga_inicial;

delimiter $$

create procedure sp_bootstrap_carga_inicial()
main: begin
    declare v_usuarios int unsigned;
    declare v_personas int unsigned;
    declare v_id_persona int unsigned;
    declare v_id_usuario int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    start transaction;
    select count(*) into v_usuarios from usuarios;
    select count(*) into v_personas from personal_atencion;
    if v_usuarios <> 0 or v_personas <> 0 then
        signal sqlstate '45000' set message_text = 'La identidad inicial solo se crea en una base sin usuarios ni personal';
    end if;

    insert into personal_atencion (nombre_completo)
    values ('Carga inicial de inventario');
    set v_id_persona = last_insert_id();

    insert into usuarios
        (usuario, password_hash, nombre_completo, id_persona, rol, activo)
    values
        ('carga_inicial', concat('!SIN-ACCESO-', uuid(), '!'), 'Carga inicial de inventario',
         v_id_persona, 'DESARROLLADOR', true);
    set v_id_usuario = last_insert_id();

    commit;
    select v_id_usuario as id_usuario, v_id_persona as id_persona;
end$$

delimiter ;

call sp_bootstrap_carga_inicial();
drop procedure sp_bootstrap_carga_inicial;
