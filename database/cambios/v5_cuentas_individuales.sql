-- ============================================================
-- v5_cuentas_individuales.sql
-- Elimina el modelo de cuenta OPERADOR compartida. Toda cuenta de
-- negocio debe corresponder a una persona activa o historica.
-- No modifica movimientos ni borra informacion.
-- ============================================================

-- La base se selecciona desde el instalador o la sesion que invoca este
-- cambio. No se fija aqui para que la regresion permanezca aislada.

drop procedure if exists sp_validar_v5_cuentas_individuales;

delimiter $$
create procedure sp_validar_v5_cuentas_individuales()
begin
    if exists (select 1 from usuarios where id_persona is null) then
        signal sqlstate '45000'
            set message_text = 'v5 requiere asignar una persona a cada cuenta existente antes de continuar';
    end if;
end$$
delimiter ;

call sp_validar_v5_cuentas_individuales();
drop procedure sp_validar_v5_cuentas_individuales;

alter table usuarios
    modify column id_persona int unsigned not null;
