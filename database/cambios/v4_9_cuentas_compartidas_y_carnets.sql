-- ============================================================
-- v4_9_cuentas_compartidas_y_carnets.sql
-- Agrega la persona que imprimio cada carnet. Solo se aplica si
-- no hay carnets historicos: no inventa una impresora pasada.
-- ============================================================

drop procedure if exists sp_validar_v4_9_sin_carnets_historicos;

delimiter $$
create procedure sp_validar_v4_9_sin_carnets_historicos()
begin
    if exists (select 1 from carnet_emitido) then
        signal sqlstate '45000'
            set message_text = 'v4.9 requiere migracion manual: existen carnets historicos sin persona impresora';
    end if;
end$$
delimiter ;

call sp_validar_v4_9_sin_carnets_historicos();
drop procedure sp_validar_v4_9_sin_carnets_historicos;

-- La restriccion anterior impedia entregar dos carnets del mismo material
-- en una sola visita. Se conserva un indice no unico para las consultas.
alter table detalle_visita
    drop index uq_detalle_visita_linea,
    add index idx_detalle_visita_linea (id_visita, id_material, tipo_movimiento);

alter table carnet_emitido
    add column id_persona_impresion int unsigned not null after id_persona,
    add constraint fk_carnet_emitido_impresion
        foreign key (id_persona_impresion) references personal_atencion (id_persona),
    add index idx_carnet_emitido_impresion (id_persona_impresion, fecha_emision);

drop trigger if exists trg_carnet_emitido_bi;

delimiter $$
create trigger trg_carnet_emitido_bi before insert on carnet_emitido for each row
begin
    declare v_tipo varchar(20);
    declare v_cantidad int unsigned;
    declare v_es_carnet boolean;
    declare v_activo_impresion boolean;
    declare v_repetido int default 0;

    select d.tipo_movimiento, d.cantidad, m.es_carnet
      into v_tipo, v_cantidad, v_es_carnet
      from detalle_visita d
      join materiales m on m.id_material = d.id_material
     where d.id_detalle = new.id_detalle_entrega;
    if v_tipo is null or v_tipo <> 'ENTREGA' or v_cantidad <> 1 or v_es_carnet <> true then
        signal sqlstate '45000' set message_text = 'Un carnet emitido requiere una entrega unitaria de un material marcado como carnet';
    end if;

    select activo into v_activo_impresion
      from personal_atencion
     where id_persona = new.id_persona_impresion;
    if v_activo_impresion is null or v_activo_impresion <> true then
        signal sqlstate '45000' set message_text = 'La persona que imprimio el carnet no existe o esta inactiva';
    end if;

    select count(*) into v_repetido from mermas where codigo_carnet = new.codigo_carnet;
    if v_repetido > 0 then
        signal sqlstate '45000' set message_text = 'El codigo del carnet ya fue registrado como merma';
    end if;
end$$
delimiter ;
