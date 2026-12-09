-- ============================================================
-- v5_6_fix_kardex_devolucion_proveedor.sql
-- Corrige la devolucion a proveedor de una linea BUEN_ESTADO.
--
-- Defecto: el kardex se insertaba con id_detalle_ingreso y
-- id_devolucion al mismo tiempo. ck_kardex_origen exige que
-- DEVOLUCION_PROVEEDOR lleve solo id_devolucion, y ademas
-- uq_kardex_detalle_ingreso impide repetir el detalle de ingreso.
--
-- La trazabilidad hacia la linea de ingreso queda en
-- devoluciones_proveedor.id_detalle_ingreso; el kardex apunta a
-- la devolucion.
--
-- Se ejecuta sobre la base activa. Despues hay que verificar los
-- permisos del rol de operacion (este script los reaplica).
-- ============================================================

drop procedure if exists sp_registrar_devolucion_proveedor;
delimiter $$
create procedure sp_registrar_devolucion_proveedor(
    in  p_id_usuario int unsigned,
    in  p_id_persona int unsigned,
    in  p_id_detalle_ingreso int unsigned,
    in  p_cantidad int,
    in  p_motivo varchar(255),
    out p_id_devolucion int unsigned
)
main: begin
    declare v_persona int unsigned;
    declare v_id_material varchar(30);
    declare v_cantidad_ingreso int unsigned;
    declare v_estado_material varchar(25);
    declare v_id_solicitud int unsigned;
    declare v_id_proveedor int unsigned;
    declare v_proveedor_nombre varchar(100);
    declare v_ya int unsigned;
    declare v_stock int unsigned;
    declare v_id_devolucion int unsigned;
    declare exit handler for sqlexception begin rollback; resignal; end;

    set p_id_devolucion = null;

    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para registrar devoluciones';
    end if;

    select id_persona into v_persona
      from usuarios
     where id_usuario = p_id_usuario
       and activo = true;

    if p_id_persona is null or v_persona is null or v_persona <> p_id_persona then
        signal sqlstate '45000' set message_text = 'La persona de la sesion no corresponde al usuario';
    end if;

    select di.id_material, di.cantidad, di.estado_material,
           i.id_solicitud_compra, s.id_proveedor,
           coalesce(pr.nombre, s.solicitado_a, 'SIN PROVEEDOR')
      into v_id_material, v_cantidad_ingreso, v_estado_material,
           v_id_solicitud, v_id_proveedor, v_proveedor_nombre
      from detalle_ingreso di
      join ingresos i on i.id_ingreso = di.id_ingreso
      join solicitudes_compra s on s.id_solicitud_compra = i.id_solicitud_compra
      left join proveedores pr on pr.id_proveedor = s.id_proveedor
     where di.id_detalle_ingreso = p_id_detalle_ingreso;

    if v_id_material is null then
        signal sqlstate '45000' set message_text = 'La linea de ingreso no existe';
    end if;

    if p_cantidad is null or p_cantidad <= 0 then
        signal sqlstate '45000' set message_text = 'La cantidad a devolver debe ser mayor que cero';
    end if;

    if p_motivo is null or char_length(trim(p_motivo)) = 0 then
        signal sqlstate '45000' set message_text = 'El motivo de la devolucion es obligatorio';
    end if;

    select coalesce(sum(cantidad), 0) into v_ya
      from devoluciones_proveedor
     where id_detalle_ingreso = p_id_detalle_ingreso;

    if p_cantidad > v_cantidad_ingreso - v_ya then
        signal sqlstate '45000' set message_text = 'La devolucion supera la cantidad disponible de la linea';
    end if;

    start transaction;
    insert into devoluciones_proveedor (
        id_usuario, id_persona, id_proveedor, proveedor,
        id_detalle_ingreso, cantidad, motivo
    ) values (
        p_id_usuario, p_id_persona, v_id_proveedor, v_proveedor_nombre,
        p_id_detalle_ingreso, p_cantidad, trim(p_motivo)
    );
    set v_id_devolucion = last_insert_id();

    if v_estado_material = 'BUEN_ESTADO' then
        select cantidad_material into v_stock
          from materiales
         where id_material = v_id_material
         for update;

        if v_stock < p_cantidad then
            signal sqlstate '45000' set message_text = 'No hay stock suficiente para devolver al proveedor';
        end if;

        insert into kardex (
            id_material, id_usuario, id_persona, id_detalle_visita,
            id_devolucion, tipo_movimiento,
            cantidad_movimiento, stock_anterior, stock_posterior, motivo
        ) values (
            v_id_material, p_id_usuario, p_id_persona, null,
            v_id_devolucion, 'DEVOLUCION_PROVEEDOR',
            -p_cantidad, v_stock, v_stock - p_cantidad,
            concat('Devolucion a proveedor: ', trim(p_motivo))
        );

        update materiales
           set cantidad_material = v_stock - p_cantidad
         where id_material = v_id_material;
    end if;

    commit;
    set p_id_devolucion = v_id_devolucion;
end$$
delimiter ;

-- El DROP anterior elimina los grants de la rutina. Se reaplican.
grant execute on procedure sp_registrar_devolucion_proveedor
    to 'rol_inventario_operacion';
