package com.globaports.backend.service;

import com.globaports.backend.dto.ProduccionDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Cola de producción: pedidos que están EN_PRODUCCION o en CONTROL_CALIDAD (solo consulta). */
@Service
@RequiredArgsConstructor
public class ProduccionService {

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<ProduccionDTO.Cola> cola() {
        String sql = """
                SELECT p.id_pedido, p.estado_actual, p.prioridad, p.nombre_cliente_snapshot AS cliente,
                       p.fecha_entrega_comprometida, p.fecha_inicio_produccion,
                       (SELECT COALESCE(SUM(d.cantidad), 0) FROM detalle_pedido d WHERE d.pedido_id = p.id_pedido) AS unidades
                FROM pedidos p
                WHERE p.estado_actual IN ('EN_PRODUCCION', 'CONTROL_CALIDAD')
                ORDER BY CASE p.prioridad WHEN 'URGENTE' THEN 0 WHEN 'ALTA' THEN 1 WHEN 'NORMAL' THEN 2 ELSE 3 END,
                         p.fecha_entrega_comprometida, p.id_pedido
                """;
        LocalDate hoy = LocalDate.now();
        return jdbc.query(sql, (rs, i) -> {
            Date fe = rs.getDate("fecha_entrega_comprometida");
            LocalDate entrega = fe == null ? null : fe.toLocalDate();
            return new ProduccionDTO.Cola(rs.getString("id_pedido"), rs.getString("estado_actual"), rs.getString("prioridad"),
                    rs.getString("cliente"), entrega, rs.getObject("fecha_inicio_produccion", LocalDateTime.class),
                    rs.getLong("unidades"), entrega != null && entrega.isBefore(hoy));
        });
    }
}
