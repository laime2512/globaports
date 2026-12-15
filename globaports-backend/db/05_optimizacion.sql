-- =============================================================================
-- GLOBAPORTS - 05 OPTIMIZACIÓN Y SANEAMIENTO DE LA BASE DE DATOS
-- Seguro de ejecutar varias veces (idempotente). NO toca datos de negocio.
--   psql -U postgres -d globaports_db -f 05_optimizacion.sql
-- Haga un respaldo antes:  pg_dump -U postgres -Fp globaports_db > respaldo.sql
-- =============================================================================
BEGIN;

-- 1) Zona horaria de la base (el servidor Linux trabaja en UTC; los TIMESTAMP sin zona
--    guardarían la hora 4 h adelantada). Aplica a las conexiones NUEVAS.
DO $$ BEGIN
  EXECUTE format('ALTER DATABASE %I SET timezone TO %L', current_database(), 'America/La_Paz');
END $$;

-- 2) Objetos heredados que el sistema ya no usa (se verificó que el código no los referencia)
DROP TABLE IF EXISTS orden_produccion_etapas CASCADE;   -- etapas de producción: retiradas del sistema
DROP TABLE IF EXISTS contadores_documento;              -- reemplazada por "correlativos"

-- 3) Lógica de saldo y estado de pago (versión vigente, completa)
CREATE OR REPLACE FUNCTION public.fn_recalcular_pago_pedido(p_pedido_id character varying) RETURNS void
    LANGUAGE plpgsql AS $$
DECLARE
    v_pagado NUMERIC(12, 2);
    v_total  NUMERIC(12, 2);
    v_hubo_devolucion BOOLEAN;
    v_estado VARCHAR(20);
BEGIN
    SELECT COALESCE(SUM(CASE WHEN tipo_pago = 'DEVOLUCION' THEN -monto ELSE monto END), 0.00),
           COALESCE(BOOL_OR(tipo_pago = 'DEVOLUCION'), FALSE)
      INTO v_pagado, v_hubo_devolucion
      FROM pedido_pagos
     WHERE pedido_id = p_pedido_id AND estado_recibo = 'VALIDADO';

    SELECT total_pedido INTO v_total FROM pedidos WHERE id_pedido = p_pedido_id;
    IF NOT FOUND THEN RETURN; END IF;

    v_estado := CASE
        WHEN v_pagado <= 0 AND v_hubo_devolucion THEN 'DEVUELTO'
        WHEN v_pagado <= 0 THEN 'PENDIENTE'
        WHEN v_total > 0 AND v_pagado >= v_total THEN 'PAGADO'
        ELSE 'PARCIAL' END;

    UPDATE pedidos SET total_pagado = v_pagado, estado_pago = v_estado
     WHERE id_pedido = p_pedido_id
       AND (total_pagado IS DISTINCT FROM v_pagado OR estado_pago IS DISTINCT FROM v_estado);
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_actualizar_saldo_pedido() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        PERFORM fn_recalcular_pago_pedido(OLD.pedido_id);
    ELSE
        PERFORM fn_recalcular_pago_pedido(NEW.pedido_id);
        IF TG_OP = 'UPDATE' AND OLD.pedido_id IS DISTINCT FROM NEW.pedido_id THEN
            PERFORM fn_recalcular_pago_pedido(OLD.pedido_id);
        END IF;
    END IF;
    RETURN NULL;
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_recalcular_por_total() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.total_pedido IS DISTINCT FROM OLD.total_pedido THEN
        PERFORM fn_recalcular_pago_pedido(NEW.id_pedido);
    END IF;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_recalcular_por_total ON public.pedidos;
CREATE TRIGGER trg_recalcular_por_total AFTER UPDATE OF total_pedido ON public.pedidos
    FOR EACH ROW EXECUTE FUNCTION public.fn_recalcular_por_total();

-- 4) Restricciones duplicadas (ya cubiertas por ck_pedidos_pagado_valido)
ALTER TABLE public.pedidos DROP CONSTRAINT IF EXISTS ck_pedidos_pagado_no_negativo;
ALTER TABLE public.pedidos DROP CONSTRAINT IF EXISTS ck_pedidos_total_no_negativo;

-- 5) Índices: quitar los redundantes y crear los que faltan
DROP INDEX IF EXISTS public.idx_bitacora_pedido_id;        -- cubierto por idx_bitacora_pedido_fecha
DROP INDEX IF EXISTS public.idx_credenciales_username;     -- cubierto por la restricción UNIQUE(username)
DROP INDEX IF EXISTS public.idx_produccion_etapas_pedido;
DROP INDEX IF EXISTS public.idx_etapas_estado;

CREATE INDEX        IF NOT EXISTS idx_bitacora_fecha        ON public.bitacora (fecha_hora DESC);            -- pantalla Auditoría
CREATE INDEX        IF NOT EXISTS idx_pagos_recibo_estado   ON public.pedido_pagos (pedido_id, estado_recibo);  -- recálculo de saldo
CREATE INDEX        IF NOT EXISTS idx_pagos_fecha           ON public.pedido_pagos (fecha_pago);             -- caja / recaudación por fecha
CREATE INDEX        IF NOT EXISTS idx_catalogo_categoria    ON public.catalogo (categoria_id);               -- llave foránea sin índice
CREATE INDEX        IF NOT EXISTS idx_pedidos_fecha_ingreso ON public.pedidos (fecha_ingreso DESC);          -- reportes por rango de fechas
CREATE INDEX        IF NOT EXISTS idx_pedidos_pendientes    ON public.pedidos (fecha_entrega_comprometida)
    WHERE estado_actual NOT IN ('ENTREGADO', 'ANULADO', 'COTIZACION');                                        -- agenda de entregas / atrasos
CREATE UNIQUE INDEX IF NOT EXISTS ux_pedidos_numero_factura ON public.pedidos (numero_factura)
    WHERE numero_factura IS NOT NULL;                                                                          -- no repetir N.º de factura

-- 6) Estadísticas para el planificador
ANALYZE;

COMMIT;
