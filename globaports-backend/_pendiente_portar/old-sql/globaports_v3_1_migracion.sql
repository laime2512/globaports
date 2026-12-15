-- ============================================================================
-- GLOBAPORTS ERP - MIGRACIÓN INCREMENTAL v3.0 -> v3.1
-- Se ejecuta SOBRE la base ya cargada con globaports_v3_completo.sql.
-- NO borra datos. Es re-ejecutable (idempotente).
-- ============================================================================
BEGIN;

-- 0. Zona horaria de la base (los TIMESTAMP no llevan zona; así Java y PostgreSQL coinciden)
DO $$ BEGIN
    EXECUTE format('ALTER DATABASE %I SET timezone TO %L', current_database(), 'America/La_Paz');
END $$;

-- 1. CONTRASEÑAS SEMILLA
--    El hash del script v3 NO corresponde a "Globaports2026*" (login imposible).
--    Este hash bcrypt (cost 12) SÍ corresponde a: Globaports2026*
UPDATE usuario_credenciales
SET password_hash = '$2b$12$W41AkD8/M6m/Qpcq7p4o6uJpE/ZEt6InHzUre8PcPX0l/VanbpCW6',
    intentos_fallidos = 0,
    bloqueado_hasta = NULL
WHERE username IN ('gpizarro', 'nramos', 'cmendoza', 'rvargas', 'lfernandez');

-- 2. CONTADORES DE DOCUMENTOS (reemplazan los UUID recortados: sin colisiones, códigos consecutivos)
CREATE TABLE IF NOT EXISTS contadores_documento (
    tipo   VARCHAR(10) NOT NULL,
    anio   INT         NOT NULL,
    ultimo BIGINT      NOT NULL DEFAULT 0 CHECK (ultimo >= 0),
    PRIMARY KEY (tipo, anio)
);

INSERT INTO contadores_documento (tipo, anio, ultimo)
SELECT split_part(id_pedido, '-', 1), split_part(id_pedido, '-', 2)::INT, MAX(split_part(id_pedido, '-', 3)::BIGINT)
FROM pedidos WHERE id_pedido ~ '^(PED|COT)-[0-9]{4}-[0-9]+$' GROUP BY 1, 2
ON CONFLICT (tipo, anio) DO UPDATE SET ultimo = GREATEST(contadores_documento.ultimo, EXCLUDED.ultimo);

INSERT INTO contadores_documento (tipo, anio, ultimo)
SELECT 'REC', split_part(codigo_recibo, '-', 2)::INT, MAX(split_part(codigo_recibo, '-', 3)::BIGINT)
FROM pedido_pagos WHERE codigo_recibo ~ '^REC-[0-9]{4}-[0-9]+$' GROUP BY 2
ON CONFLICT (tipo, anio) DO UPDATE SET ultimo = GREATEST(contadores_documento.ultimo, EXCLUDED.ultimo);

INSERT INTO contadores_documento (tipo, anio, ultimo)
SELECT 'BIT', split_part(codigo_bitacora, '-', 2)::INT, MAX(split_part(codigo_bitacora, '-', 3)::BIGINT)
FROM bitacora WHERE codigo_bitacora ~ '^BIT-[0-9]{4}-[0-9]+$' GROUP BY 2
ON CONFLICT (tipo, anio) DO UPDATE SET ultimo = GREATEST(contadores_documento.ultimo, EXCLUDED.ultimo);

-- 3. PERMISO NUEVO PARA AUDITORÍA
INSERT INTO permisos (codigo, modulo, descripcion)
VALUES ('AUDITORIA_VER', 'SEGURIDAD', 'Consultar la bitácora de auditoría')
ON CONFLICT (codigo) DO NOTHING;

INSERT INTO rol_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.codigo = 'ADMIN' AND p.codigo = 'AUDITORIA_VER'
ON CONFLICT DO NOTHING;

-- 4. PAGOS: recálculo centralizado (ahora contempla DEVUELTO, cambio de pedido y cambio de total)
CREATE OR REPLACE FUNCTION fn_recalcular_pago_pedido(p_pedido_id VARCHAR)
RETURNS VOID AS $$
DECLARE
    v_pagado NUMERIC(12, 2);
    v_total  NUMERIC(12, 2);
    v_hubo_devolucion BOOLEAN;
BEGIN
    SELECT COALESCE(SUM(CASE WHEN tipo_pago = 'DEVOLUCION' THEN -monto ELSE monto END), 0.00),
           COALESCE(BOOL_OR(tipo_pago = 'DEVOLUCION'), FALSE)
      INTO v_pagado, v_hubo_devolucion
      FROM pedido_pagos
     WHERE pedido_id = p_pedido_id AND estado_recibo = 'VALIDADO';

    SELECT total_pedido INTO v_total FROM pedidos WHERE id_pedido = p_pedido_id;
    IF NOT FOUND THEN RETURN; END IF;

    UPDATE pedidos
       SET total_pagado = v_pagado,
           estado_pago = CASE
               WHEN v_pagado <= 0 AND v_hubo_devolucion THEN 'DEVUELTO'
               WHEN v_pagado <= 0 THEN 'PENDIENTE'
               WHEN v_total > 0 AND v_pagado >= v_total THEN 'PAGADO'
               ELSE 'PARCIAL'
           END
     WHERE id_pedido = p_pedido_id
       AND (total_pagado IS DISTINCT FROM v_pagado OR estado_pago IS DISTINCT FROM CASE
               WHEN v_pagado <= 0 AND v_hubo_devolucion THEN 'DEVUELTO'
               WHEN v_pagado <= 0 THEN 'PENDIENTE'
               WHEN v_total > 0 AND v_pagado >= v_total THEN 'PAGADO'
               ELSE 'PARCIAL' END);
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION fn_actualizar_saldo_pedido()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        PERFORM fn_recalcular_pago_pedido(OLD.pedido_id);
    ELSE
        PERFORM fn_recalcular_pago_pedido(NEW.pedido_id);
        IF TG_OP = 'UPDATE' AND OLD.pedido_id IS DISTINCT FROM NEW.pedido_id THEN
            PERFORM fn_recalcular_pago_pedido(OLD.pedido_id);
        END IF;
    END IF;
    RETURN NULL; -- trigger AFTER: el valor de retorno se ignora
END;
$$ LANGUAGE plpgsql;

-- Si cambia el total del pedido, el estado de pago debe recalcularse
CREATE OR REPLACE FUNCTION fn_recalcular_por_total()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.total_pedido IS DISTINCT FROM OLD.total_pedido THEN
        PERFORM fn_recalcular_pago_pedido(NEW.id_pedido);
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_recalcular_por_total ON pedidos;
CREATE TRIGGER trg_recalcular_por_total
AFTER UPDATE OF total_pedido ON pedidos
FOR EACH ROW EXECUTE FUNCTION fn_recalcular_por_total();

-- 5. HITOS DE FECHAS: al volver de CONTROL_CALIDAD a producción (reproceso) se reabre la fecha fin
CREATE OR REPLACE FUNCTION fn_fechas_hito_pedido()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.estado_actual IS DISTINCT FROM OLD.estado_actual THEN
        IF NEW.estado_actual = 'EN_PRODUCCION' THEN
            IF NEW.fecha_inicio_produccion IS NULL THEN
                NEW.fecha_inicio_produccion := CURRENT_TIMESTAMP;
            END IF;
            IF OLD.estado_actual IN ('CONTROL_CALIDAD', 'LISTO_ENTREGA') THEN
                NEW.fecha_fin_produccion := NULL;
            END IF;
        ELSIF NEW.estado_actual IN ('CONTROL_CALIDAD', 'LISTO_ENTREGA') AND NEW.fecha_fin_produccion IS NULL THEN
            NEW.fecha_fin_produccion := CURRENT_TIMESTAMP;
        ELSIF NEW.estado_actual = 'ENTREGADO' AND NEW.fecha_entrega_real IS NULL THEN
            NEW.fecha_entrega_real := CURRENT_TIMESTAMP;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 6. VISTA: las cotizaciones vencidas ya no aparecen como "ATRASADO EN PLANTA"
CREATE OR REPLACE VIEW vw_reporte_general_pedidos AS
SELECT
    p.id_pedido,
    p.tipo_documento,
    p.fecha_ingreso,
    p.fecha_entrega_comprometida,
    p.fecha_entrega_real,
    CASE
        WHEN p.estado_actual = 'COTIZACION' THEN 'COTIZACION'
        WHEN p.estado_actual = 'ENTREGADO' AND p.fecha_entrega_real::DATE <= p.fecha_entrega_comprometida THEN 'A TIEMPO'
        WHEN p.estado_actual = 'ENTREGADO' AND p.fecha_entrega_real::DATE > p.fecha_entrega_comprometida THEN 'ENTREGADO CON RETRASO'
        WHEN p.estado_actual NOT IN ('ENTREGADO', 'ANULADO') AND CURRENT_DATE > p.fecha_entrega_comprometida THEN 'ATRASADO EN PLANTA'
        ELSE 'EN PLAZO'
    END AS indicador_cumplimiento,
    p.estado_actual,
    p.prioridad,
    p.nombre_cliente_snapshot AS cliente,
    p.ci_nit_snapshot AS ci_nit,
    p.celular_cliente_snapshot AS celular,
    u.nombre_completo AS vendedor,
    p.con_factura,
    COALESCE(SUM(dp.cantidad), 0) AS total_unidades,
    COALESCE(SUM(dp.area_total), 0) AS total_m2,
    p.total_pedido,
    COALESCE(SUM(dp.costo_unitario_snapshot * dp.cantidad), 0) AS costo_estimado_total,
    (p.total_pedido - COALESCE(SUM(dp.costo_unitario_snapshot * dp.cantidad), 0)) AS margen_bruto_estimado,
    p.total_pagado,
    p.saldo_pendiente,
    p.estado_pago
FROM pedidos p
JOIN usuarios u ON p.usuario_vendedor_id = u.id
LEFT JOIN detalle_pedido dp ON p.id_pedido = dp.pedido_id
GROUP BY p.id_pedido, u.nombre_completo;

-- 7. INTEGRIDAD E ÍNDICES
ALTER TABLE pedidos DROP CONSTRAINT IF EXISTS ck_pedidos_total_no_negativo;
ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_total_no_negativo CHECK (total_pedido >= 0);
ALTER TABLE pedidos DROP CONSTRAINT IF EXISTS ck_pedidos_pagado_no_negativo;
ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_pagado_no_negativo CHECK (total_pagado >= 0);
ALTER TABLE pedidos DROP CONSTRAINT IF EXISTS ck_pedidos_descuento_valido;
ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_descuento_valido CHECK (descuento_global <= subtotal_productos);

CREATE UNIQUE INDEX IF NOT EXISTS ux_pedidos_numero_factura ON pedidos (numero_factura) WHERE numero_factura IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_pedidos_vendedor ON pedidos (usuario_vendedor_id, fecha_ingreso DESC);
CREATE INDEX IF NOT EXISTS idx_pedidos_cliente ON pedidos (cliente_id);
CREATE INDEX IF NOT EXISTS idx_pagos_recibo_estado ON pedido_pagos (pedido_id, estado_recibo);
CREATE INDEX IF NOT EXISTS idx_bitacora_fecha ON bitacora (fecha_hora DESC);
CREATE INDEX IF NOT EXISTS idx_etapas_estado ON orden_produccion_etapas (estado_etapa);

COMMIT;
