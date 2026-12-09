-- ============================================================
-- 12_procedimiento_material_inicial.sql  (v4.7)
-- Alta administrativa de un material y de su saldo inicial.
-- El saldo entra al kardex como AJUSTE en la misma transaccion.
-- ============================================================

drop procedure if exists sp_crear_material_inicial;

delimiter $$

create procedure sp_crear_material_inicial(
    in p_id_usuario       int unsigned,
    in p_id_persona       int unsigned,
    in p_id_material      varchar(30),
    in p_nombre_material  varchar(100),
    in p_cantidad_inicial int unsigned,
    in p_es_carnet        boolean,
    in p_precio_material  decimal(10,2),
    in p_motivo           varchar(255)
)
main: begin
    declare v_activo_usuario boolean;
    declare v_rol_usuario varchar(15);
    declare v_persona_usuario int unsigned;
    declare v_activo_persona boolean;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_id_usuario is null or p_id_persona is null
       or p_id_material is null or trim(p_id_material) not regexp '^[A-Za-z0-9-]+$'
       or char_length(trim(p_id_material)) > 30
       or p_nombre_material is null or char_length(trim(p_nombre_material)) = 0
       or char_length(trim(p_nombre_material)) > 100
       or p_cantidad_inicial is null
       or p_es_carnet is null
       or (p_precio_material is not null and p_precio_material < 0)
       or p_motivo is null or char_length(trim(p_motivo)) = 0 then
        signal sqlstate '45000' set message_text = 'El material inicial requiere datos validos, cantidad y motivo';
    end if;

    start transaction;

    select max(activo), max(rol), max(id_persona)
      into v_activo_usuario, v_rol_usuario, v_persona_usuario
      from usuarios
     where id_usuario = p_id_usuario;
    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario que crea el material no existe o esta inactivo';
    end if;
    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede crear materiales';
    end if;

    select max(activo) into v_activo_persona
      from personal_atencion
     where id_persona = p_id_persona;
    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000' set message_text = 'La persona responsable no existe o esta inactiva';
    end if;
    if v_persona_usuario is not null and v_persona_usuario <> p_id_persona then
        signal sqlstate '45000' set message_text = 'El usuario esta ligado a otra persona de atencion';
    end if;

    insert into materiales
        (id_material, nombre_material, cantidad_material, precio_material, activo, es_carnet)
    values
        (trim(p_id_material), trim(p_nombre_material), 0, p_precio_material, true, p_es_carnet);

    if p_cantidad_inicial > 0 then
        insert into kardex
            (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
             motivo, id_usuario, id_persona)
        values
            (trim(p_id_material), 'AJUSTE', p_cantidad_inicial, 0, p_cantidad_inicial,
             trim(p_motivo), p_id_usuario, p_id_persona);
        update materiales
           set cantidad_material = p_cantidad_inicial
         where id_material = trim(p_id_material);
    end if;

    commit;
end$$

delimiter ;
