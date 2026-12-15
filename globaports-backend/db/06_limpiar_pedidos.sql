-- =============================================================================
-- GLOBAPORTS - 06 LIMPIAR DATOS DE PRUEBA / OPERACIÓN
-- BORRA: pedidos, cotizaciones, detalle, pagos, bitácora, clientes y reinicia la numeración.
-- CONSERVA: usuarios, credenciales, roles, permisos, menús, categorías y catálogo de productos.
--
--   1) Respaldo:  pg_dump -U postgres -Fp globaports_db > respaldo_antes_de_limpiar.sql
--   2) Ejecutar:  psql -U postgres -d globaports_db -f 06_limpiar_pedidos.sql
-- =============================================================================
\set ON_ERROR_STOP on
BEGIN;

SELECT 'ANTES' AS momento,
       (SELECT count(*) FROM pedidos)        AS pedidos,
       (SELECT count(*) FROM pedido_pagos)   AS pagos,
       (SELECT count(*) FROM bitacora)       AS bitacora,
       (SELECT count(*) FROM clientes)       AS clientes,
       (SELECT count(*) FROM usuarios)       AS usuarios,
       (SELECT count(*) FROM catalogo)       AS productos;

-- TRUNCATE no dispara triggers; CASCADE alcanza cualquier tabla heredada que referencie pedidos.
TRUNCATE TABLE pedido_pagos, bitacora, detalle_pedido, pedidos, clientes, correlativos
    RESTART IDENTITY CASCADE;

SELECT 'DESPUES' AS momento,
       (SELECT count(*) FROM pedidos)        AS pedidos,
       (SELECT count(*) FROM pedido_pagos)   AS pagos,
       (SELECT count(*) FROM bitacora)       AS bitacora,
       (SELECT count(*) FROM clientes)       AS clientes,
       (SELECT count(*) FROM usuarios)       AS usuarios,
       (SELECT count(*) FROM catalogo)       AS productos;

COMMIT;
VACUUM ANALYZE;
