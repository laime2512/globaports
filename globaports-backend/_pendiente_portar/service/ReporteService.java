package com.globaports.backend.service;

import com.globaports.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reportes sobre las vistas SQL. Solo lectura y siempre con parámetros enlazados (sin concatenar valores). */
@Service
@RequiredArgsConstructor
public class ReporteService {

    private static final int LIMITE_FILAS = 2000;

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> pedidos(LocalDate desde, LocalDate hasta, String estado) {
        StringBuilder sql = new StringBuilder("SELECT * FROM vw_reporte_general_pedidos WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (desde != null) { sql.append(" AND fecha_ingreso::date >= ?"); args.add(desde); }
        if (hasta != null) { sql.append(" AND fecha_ingreso::date <= ?"); args.add(hasta); }
        if (estado != null && !estado.isBlank()) { sql.append(" AND estado_actual = ?"); args.add(estado); }
        sql.append(" ORDER BY fecha_ingreso DESC LIMIT ").append(LIMITE_FILAS);
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    /** Solo recibos VALIDADOS. Las devoluciones restan (la vista cruda las muestra como montos positivos). */
    @Transactional(readOnly = true)
    public Map<String, Object> recaudacion(LocalDate desde, LocalDate hasta) {
        LocalDate d = desde != null ? desde : LocalDate.now().withDayOfMonth(1);
        LocalDate h = hasta != null ? hasta : LocalDate.now();

        List<Map<String, Object>> detalle = jdbc.queryForList("""
                SELECT * FROM vw_reporte_recaudacion_pagos
                WHERE fecha BETWEEN ? AND ? AND estado_recibo = 'VALIDADO'
                ORDER BY fecha_hora DESC LIMIT %d
                """.formatted(LIMITE_FILAS), d, h);

        List<Map<String, Object>> porMetodo = jdbc.queryForList("""
                SELECT metodo_pago,
                       COUNT(*) AS recibos,
                       SUM(CASE WHEN tipo_pago = 'DEVOLUCION' THEN -monto ELSE monto END) AS neto
                FROM vw_reporte_recaudacion_pagos
                WHERE fecha BETWEEN ? AND ? AND estado_recibo = 'VALIDADO'
                GROUP BY metodo_pago ORDER BY neto DESC
                """, d, h);

        Map<String, Object> total = jdbc.queryForMap("""
                SELECT COALESCE(SUM(CASE WHEN tipo_pago = 'DEVOLUCION' THEN -monto ELSE monto END), 0) AS neto
                FROM vw_reporte_recaudacion_pagos
                WHERE fecha BETWEEN ? AND ? AND estado_recibo = 'VALIDADO'
                """, d, h);

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("desde", d);
        r.put("hasta", h);
        r.put("totalNeto", total.get("neto"));
        r.put("porMetodo", porMetodo);
        r.put("detalle", detalle);
        return r;
    }

    /**
     * Tablero inicial. Cada usuario solo ve cifras de lo que puede ver; los montos y márgenes
     * solo aparecen con REPORTE_VER.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> dashboard(AuthUser user) {
        boolean todos = user.tiene("PEDIDO_VER_TODOS");
        String filtro = todos ? "" : " AND usuario_vendedor_id = ?";
        Object[] args = todos ? new Object[0] : new Object[]{user.id()};

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("pedidosPorEstado", jdbc.queryForList(
                "SELECT estado_actual, COUNT(*) AS cantidad FROM pedidos WHERE 1=1" + filtro
                        + " GROUP BY estado_actual ORDER BY estado_actual", args));
        r.put("atrasados", jdbc.queryForObject(
                "SELECT COUNT(*) FROM pedidos WHERE estado_actual NOT IN ('ENTREGADO','ANULADO','COTIZACION')"
                        + " AND fecha_entrega_comprometida < CURRENT_DATE" + filtro, Long.class, args));
        r.put("porEntregarEstaSemana", jdbc.queryForObject(
                "SELECT COUNT(*) FROM pedidos WHERE estado_actual NOT IN ('ENTREGADO','ANULADO','COTIZACION')"
                        + " AND fecha_entrega_comprometida BETWEEN CURRENT_DATE AND CURRENT_DATE + 7" + filtro,
                Long.class, args));

        if (user.tiene("REPORTE_VER")) {
            r.put("saldoPorCobrar", jdbc.queryForObject(
                    "SELECT COALESCE(SUM(saldo_pendiente), 0) FROM pedidos"
                            + " WHERE estado_actual NOT IN ('ANULADO','COTIZACION')", java.math.BigDecimal.class));
            r.put("recaudadoMes", jdbc.queryForObject("""
                    SELECT COALESCE(SUM(CASE WHEN tipo_pago = 'DEVOLUCION' THEN -monto ELSE monto END), 0)
                    FROM pedido_pagos
                    WHERE estado_recibo = 'VALIDADO' AND date_trunc('month', fecha_pago) = date_trunc('month', CURRENT_DATE)
                    """, java.math.BigDecimal.class));
        }
        return r;
    }
}
