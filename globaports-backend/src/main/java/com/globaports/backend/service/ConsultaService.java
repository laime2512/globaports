package com.globaports.backend.service;

import com.globaports.backend.dto.ConsultasDTO.*;
import com.globaports.backend.dto.PaginaDTO;
import com.globaports.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Consultas de solo lectura (dashboard, caja, reportes, auditoría) sobre las tablas y vistas del esquema. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsultaService {

    private final JdbcTemplate jdbc;

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static LocalDate fecha(Date d) {
        return d == null ? null : d.toLocalDate();
    }

    // ------------------------------------------------------------------ dashboard

    public Dashboard dashboard(AuthUser user) {
        boolean todos = user.tiene("PEDIDO_VER_TODOS");
        String filtro = todos ? "" : " AND usuario_vendedor_id = " + user.userId();   // userId es Long (no texto del usuario)

        List<EstadoConteo> porEstado = jdbc.query(
                "SELECT estado_actual, COUNT(*) AS n FROM pedidos WHERE TRUE" + filtro + " GROUP BY estado_actual ORDER BY estado_actual",
                (rs, i) -> new EstadoConteo(rs.getString("estado_actual"), rs.getLong("n")));

        Long atrasados = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pedidos WHERE estado_actual IN ('INGRESO','EN_PRODUCCION','CONTROL_CALIDAD','LISTO_ENTREGA') "
                        + "AND fecha_entrega_comprometida < CURRENT_DATE" + filtro, Long.class);
        BigDecimal porCobrar = jdbc.queryForObject(
                "SELECT COALESCE(SUM(saldo_pendiente),0) FROM pedidos WHERE estado_actual NOT IN ('COTIZACION','ANULADO') AND saldo_pendiente > 0" + filtro,
                BigDecimal.class);
        BigDecimal ventasMes = jdbc.queryForObject(
                "SELECT COALESCE(SUM(total_pedido),0) FROM pedidos WHERE tipo_documento = 'PEDIDO' AND estado_actual <> 'ANULADO' "
                        + "AND date_trunc('month', fecha_ingreso) = date_trunc('month', CURRENT_DATE)" + filtro, BigDecimal.class);

        BigDecimal hoy = null, mes = null;
        if (user.tiene("PAGO_REGISTRAR") || user.tiene("REPORTE_VER")) {
            String neto = "SELECT COALESCE(SUM(CASE WHEN tipo_pago = 'DEVOLUCION' THEN -monto ELSE monto END),0) FROM pedido_pagos "
                    + "WHERE estado_recibo = 'VALIDADO' AND ";
            hoy = jdbc.queryForObject(neto + "fecha_pago::date = CURRENT_DATE", BigDecimal.class);
            mes = jdbc.queryForObject(neto + "date_trunc('month', fecha_pago) = date_trunc('month', CURRENT_DATE)", BigDecimal.class);
        }
        return new Dashboard(porEstado, atrasados == null ? 0 : atrasados, nz(porCobrar), nz(ventasMes),
                hoy == null ? null : nz(hoy), mes == null ? null : nz(mes));
    }

    // ------------------------------------------------------------------ caja

    public Caja caja(LocalDate desde, LocalDate hasta, String metodo, String estado) {
        StringBuilder sql = new StringBuilder("SELECT * FROM vw_reporte_recaudacion_pagos WHERE TRUE");
        List<Object> args = new ArrayList<>();
        if (desde != null) { sql.append(" AND fecha >= ?"); args.add(Date.valueOf(desde)); }
        if (hasta != null) { sql.append(" AND fecha <= ?"); args.add(Date.valueOf(hasta)); }
        if (metodo != null && !metodo.isBlank()) { sql.append(" AND metodo_pago = ?"); args.add(metodo); }
        if (estado != null && !estado.isBlank()) { sql.append(" AND estado_recibo = ?"); args.add(estado); }
        sql.append(" ORDER BY fecha_hora DESC LIMIT 1000");

        List<PagoCaja> pagos = jdbc.query(sql.toString(), (rs, i) -> new PagoCaja(rs.getLong("pago_id"), rs.getString("codigo_recibo"),
                rs.getObject("fecha_hora", LocalDateTime.class), rs.getString("pedido_id"), rs.getString("cliente"),
                rs.getString("tipo_pago"), rs.getString("metodo_pago"), rs.getBigDecimal("monto"),
                rs.getString("referencia_comprobante"), rs.getString("cobrado_por"), rs.getString("estado_recibo")), args.toArray());

        java.util.Map<String, BigDecimal> porMetodo = new java.util.TreeMap<>();
        BigDecimal neto = BigDecimal.ZERO;
        for (PagoCaja p : pagos) {
            if (!"VALIDADO".equals(p.estadoRecibo())) continue;
            BigDecimal m = "DEVOLUCION".equals(p.tipoPago()) ? p.monto().negate() : p.monto();
            porMetodo.merge(p.metodoPago(), m, BigDecimal::add);
            neto = neto.add(m);
        }
        List<TotalMetodo> totales = porMetodo.entrySet().stream().map(e -> new TotalMetodo(e.getKey(), e.getValue())).toList();
        return new Caja(totales, neto, pagos);
    }

    public List<PorCobrar> porCobrar(AuthUser user) {
        String filtro = user.tiene("PEDIDO_VER_TODOS") ? "" : " AND usuario_vendedor_id = " + user.userId();
        return jdbc.query("SELECT id_pedido, nombre_cliente_snapshot, celular_cliente_snapshot, estado_actual, fecha_entrega_comprometida, "
                        + "total_pedido, total_pagado, saldo_pendiente FROM pedidos "
                        + "WHERE estado_actual NOT IN ('COTIZACION','ANULADO') AND saldo_pendiente > 0" + filtro
                        + " ORDER BY fecha_entrega_comprometida, id_pedido LIMIT 500",
                (rs, i) -> new PorCobrar(rs.getString("id_pedido"), rs.getString("nombre_cliente_snapshot"),
                        rs.getString("celular_cliente_snapshot"), rs.getString("estado_actual"),
                        fecha(rs.getDate("fecha_entrega_comprometida")), rs.getBigDecimal("total_pedido"),
                        rs.getBigDecimal("total_pagado"), rs.getBigDecimal("saldo_pendiente")));
    }

    // ------------------------------------------------------------------ reportes

    public List<ReportePedido> reportePedidos(LocalDate desde, LocalDate hasta, String estado) {
        StringBuilder sql = new StringBuilder("SELECT * FROM vw_reporte_general_pedidos WHERE TRUE");
        List<Object> args = new ArrayList<>();
        if (desde != null) { sql.append(" AND fecha_ingreso::date >= ?"); args.add(Date.valueOf(desde)); }
        if (hasta != null) { sql.append(" AND fecha_ingreso::date <= ?"); args.add(Date.valueOf(hasta)); }
        if (estado != null && !estado.isBlank()) { sql.append(" AND estado_actual = ?"); args.add(estado); }
        sql.append(" ORDER BY fecha_ingreso DESC LIMIT 2000");
        return jdbc.query(sql.toString(), (rs, i) -> new ReportePedido(rs.getString("id_pedido"), rs.getString("tipo_documento"),
                rs.getObject("fecha_ingreso", LocalDateTime.class), fecha(rs.getDate("fecha_entrega_comprometida")),
                rs.getObject("fecha_entrega_real", LocalDateTime.class), rs.getString("indicador_cumplimiento"),
                rs.getString("estado_actual"), rs.getString("prioridad"), rs.getString("cliente"), rs.getString("vendedor"),
                rs.getBoolean("con_factura"), rs.getLong("total_unidades"), rs.getBigDecimal("total_m2"),
                rs.getBigDecimal("total_pedido"), rs.getBigDecimal("costo_estimado_total"), rs.getBigDecimal("margen_bruto_estimado"),
                rs.getBigDecimal("total_pagado"), rs.getBigDecimal("saldo_pendiente"), rs.getString("estado_pago")), args.toArray());
    }

    // ------------------------------------------------------------------ auditoría

    /** Resumen de la bitácora: actividad por usuario y tiempo promedio que los pedidos permanecen en cada estado. */
    public ResumenBitacora resumenBitacora(LocalDate desde, LocalDate hasta) {
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        List<Object> args = new ArrayList<>();
        if (desde != null) { where.append(" AND b.fecha_hora::date >= ?"); args.add(Date.valueOf(desde)); }
        if (hasta != null) { where.append(" AND b.fecha_hora::date <= ?"); args.add(Date.valueOf(hasta)); }
        Object[] a = args.toArray();

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM bitacora b" + where, Long.class, a);
        Long pedidos = jdbc.queryForObject("SELECT COUNT(DISTINCT b.pedido_id) FROM bitacora b" + where, Long.class, a);
        Long reprocesos = jdbc.queryForObject("SELECT COUNT(*) FROM bitacora b" + where
                + " AND b.estado_anterior = 'CONTROL_CALIDAD' AND b.estado_nuevo = 'EN_PRODUCCION'", Long.class, a);
        Long anulaciones = jdbc.queryForObject("SELECT COUNT(*) FROM bitacora b" + where + " AND b.estado_nuevo = 'ANULADO'", Long.class, a);

        List<ResumenUsuario> porUsuario = jdbc.query(
                "SELECT u.nombre_completo, b.rol_ejecutor, COUNT(*) AS n FROM bitacora b JOIN usuarios u ON u.id = b.usuario_id" + where
                        + " GROUP BY u.nombre_completo, b.rol_ejecutor ORDER BY n DESC, u.nombre_completo",
                (rs, i) -> new ResumenUsuario(rs.getString(1), rs.getString(2), rs.getLong(3)), a);

        // tiempo en cada estado = diferencia entre un cambio y el siguiente del mismo pedido (solo estados ya abandonados)
        List<ResumenEstado> porEstado = jdbc.query(
                "WITH ev AS (SELECT b.pedido_id, b.estado_nuevo, b.fecha_hora, LEAD(b.fecha_hora) OVER (PARTITION BY b.pedido_id ORDER BY b.fecha_hora, b.id) AS sig "
                        + "FROM bitacora b" + where + ") "
                        + "SELECT estado_nuevo, COUNT(*) AS cambios, AVG(EXTRACT(EPOCH FROM (sig - fecha_hora)) / 3600.0) AS horas "
                        + "FROM ev GROUP BY estado_nuevo ORDER BY CASE estado_nuevo WHEN 'COTIZACION' THEN 1 WHEN 'INGRESO' THEN 2 WHEN 'EN_PRODUCCION' THEN 3 "
                        + "WHEN 'CONTROL_CALIDAD' THEN 4 WHEN 'LISTO_ENTREGA' THEN 5 WHEN 'ENTREGADO' THEN 6 ELSE 7 END",
                (rs, i) -> {
                    BigDecimal horas = rs.getBigDecimal(3);
                    return new ResumenEstado(rs.getString(1), rs.getLong(2), horas == null ? null : horas.doubleValue());
                }, a);
        return new ResumenBitacora(total == null ? 0 : total, pedidos == null ? 0 : pedidos,
                reprocesos == null ? 0 : reprocesos, anulaciones == null ? 0 : anulaciones, porUsuario, porEstado);
    }

    public PaginaDTO<BitacoraFila> bitacora(String pedidoId, String usuario, LocalDate desde, LocalDate hasta, int page, int size) {
        int tam = Math.min(Math.max(size, 1), 100);
        int pag = Math.max(page, 0);
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        List<Object> args = new ArrayList<>();
        if (pedidoId != null && !pedidoId.isBlank()) { where.append(" AND b.pedido_id ILIKE ?"); args.add("%" + pedidoId.trim() + "%"); }
        if (usuario != null && !usuario.isBlank()) { where.append(" AND u.nombre_completo ILIKE ?"); args.add("%" + usuario.trim() + "%"); }
        if (desde != null) { where.append(" AND b.fecha_hora::date >= ?"); args.add(Date.valueOf(desde)); }
        if (hasta != null) { where.append(" AND b.fecha_hora::date <= ?"); args.add(Date.valueOf(hasta)); }
        String from = " FROM bitacora b JOIN usuarios u ON u.id = b.usuario_id" + where;

        Long total = jdbc.queryForObject("SELECT COUNT(*)" + from, Long.class, args.toArray());
        List<Object> args2 = new ArrayList<>(args);
        args2.add(tam);
        args2.add((long) pag * tam);
        List<BitacoraFila> filas = jdbc.query(
                "SELECT b.codigo_bitacora, b.fecha_hora, b.pedido_id, b.estado_anterior, b.estado_nuevo, u.nombre_completo, b.rol_ejecutor, b.observaciones"
                        + from + " ORDER BY b.fecha_hora DESC, b.id DESC LIMIT ? OFFSET ?",
                (rs, i) -> new BitacoraFila(rs.getString("codigo_bitacora"), rs.getObject("fecha_hora", LocalDateTime.class),
                        rs.getString("pedido_id"), rs.getString("estado_anterior"), rs.getString("estado_nuevo"),
                        rs.getString("nombre_completo"), rs.getString("rol_ejecutor"), rs.getString("observaciones")), args2.toArray());
        long t = total == null ? 0 : total;
        return new PaginaDTO<>(filas, pag, tam, t, (int) ((t + tam - 1) / tam));
    }
}
