# Especificación de exportaciones Excel

## Reglas comunes

- La aplicación genera un archivo `.xlsx` por cada informe solicitado y abre **Guardar como**. El nombre y carpeta se pueden cambiar antes de guardar.
- El nombre sugerido incluye tipo de informe, período consultado, criterio y fecha de exportación para evitar sobrescrituras.
- El período es el mes que se consulta; la fecha de envío es la fecha automática en que se exporta el archivo. En la hoja se muestra como `dd/MM/yyyy`; en el nombre se usa `yyyy-MM-dd`.
- Las cabeceras se repiten en cada página impresa. Los totales aparecen solo al final del informe.
- No se usan colores mensuales, logos, sellos ni espacios de firma. Las firmas físicas se agregan fuera de la aplicación si son necesarias.
- La emisión se registrará después en el módulo formal de reportes, con emisor, fecha, período, criterio y nombre final del archivo. Cancelar **Guardar como** no crea un reporte emitido.

## Caso 1: constancia de entrega de carné

### Encabezado

```text
UNIDAD DE ACTUALIZACIÓN DE DATOS
INFORME DE CONSTANCIA DE ENTREGA DE CARNÉ BAJO RENGLÓN {renglón}
{MES EN MAYÚSCULAS} DE {AÑO}
FECHA DE ENVÍO A LA UNIDAD DE ARCHIVO {fecha_exportación}
```

Ejemplo:

```text
UNIDAD DE ACTUALIZACIÓN DE DATOS
INFORME DE CONSTANCIA DE ENTREGA DE CARNÉ BAJO RENGLÓN 011
OCTUBRE DE 2026
FECHA DE ENVÍO A LA UNIDAD DE ARCHIVO 12/11/2026
```

### Nombre sugerido

```text
INFORME CONSTANCIA DE ENTREGA DE CARNÉ - OCTUBRE 2026 - RENGLÓN 011 - 2026-11-12.xlsx
```

### Datos

La fuente es `sp_listar_constancia_carnets(mes, renglon)`. Muestra una fila por carnet emitido con las columnas `No.`, `ID`, `APELLIDO 1`, `APELLIDO 2`, `NOMBRES` y `TARJETA`. Al final se incluye `TOTAL DE CONSTANCIAS REMITIDAS A LA UNIDAD DE ARCHIVO`.

## Caso 2: informe mensual de inventario de materiales

### Encabezado

```text
UNIDAD DE ACTUALIZACIÓN DE DATOS
INFORME INVENTARIO RRHH
{MES EN MAYÚSCULAS} DE {AÑO}
FECHA DE ENVÍO A LA UNIDAD DE ARCHIVO {fecha_exportación}
```

`RECEPCIÓN` y `CAFETERÍA` son ubicaciones internas de RRHH, no bodegas ni categorías de stock. Como un material puede usarse en más de una ubicación y el modelo tiene una sola bodega, el único informe mensual de inventario que se genera por ahora es `RRHH`. No se debe etiquetar un archivo como `RECEPCIÓN` o `CAFETERÍA` mientras no exista una asignación de movimientos por área.

### Nombre sugerido

```text
INFORME INVENTARIO RRHH - OCTUBRE 2026 - 2026-11-12.xlsx
```

### Datos

Este informe usa el kardex, no la constancia de carnets. Presenta una fila por material activo con estas columnas:

| No. | Código | Material | Saldo inicial | Entradas | Salidas | Saldo final |
|---:|---|---|---:|---:|---:|---:|

- **Saldo inicial:** saldo del material al inicio del primer día del mes.
- **Entradas:** suma de los movimientos positivos del mes.
- **Salidas:** valor absoluto de la suma de los movimientos negativos del mes.
- **Saldo final:** saldo inicial + entradas - salidas.

No se agrega valor monetario ni un total general de unidades: los costos siguen pendientes y sumar unidades de materiales distintos no representa una medida útil. La aplicación mostrará el número de materiales incluidos.

### Referencia de bienes patrimoniales

El documento de resguardo de bienes es una referencia de presentación, no la fuente de este reporte mensual. Sus campos de responsable, NIT, número de resguardo, número de bien, observaciones y valor corresponden a bienes patrimoniales individuales. Los bienes se verifican en su propio módulo y no pasan por kardex; un futuro resguardo de bienes deberá definirse como un tercer tipo de salida.
