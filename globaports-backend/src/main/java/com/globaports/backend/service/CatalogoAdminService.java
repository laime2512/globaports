package com.globaports.backend.service;

import com.globaports.backend.dto.AdminDTO;
import com.globaports.backend.exception.ConflictoException;
import com.globaports.backend.exception.RecursoNoEncontradoException;
import com.globaports.backend.exception.ReglaNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Alta y edición del catálogo de precios. Un cambio de precio solo afecta cotizaciones NUEVAS:
 * las ya creadas guardan su precio aplicado (ver PedidoCalculadora.lineaCongelada).
 */
@Service
@RequiredArgsConstructor
public class CatalogoAdminService {

    private final JdbcTemplate jdbc;

    private static final String SELECT = """
            SELECT i.codigo_item, c.codigo AS cat_codigo, c.nombre AS cat_nombre, c.unidad_cobro, i.especificacion,
                   i.descripcion_completa, i.precio_base, i.precio_con_factura, i.costo_produccion_est,
                   i.tiempo_est_prod_dias, i.estado
            FROM catalogo i JOIN categorias c ON c.id = i.categoria_id
            """;

    private List<AdminDTO.CatalogoAdmin> consultar(String where, Object... args) {
        return jdbc.query(SELECT + where + " ORDER BY c.codigo, i.codigo_item",
                (rs, n) -> new AdminDTO.CatalogoAdmin(rs.getString("codigo_item"), rs.getString("cat_codigo"),
                        rs.getString("cat_nombre"), rs.getString("unidad_cobro"), rs.getString("especificacion"),
                        rs.getString("descripcion_completa"), rs.getBigDecimal("precio_base"),
                        rs.getBigDecimal("precio_con_factura"), rs.getBigDecimal("costo_produccion_est"),
                        rs.getInt("tiempo_est_prod_dias"), rs.getString("estado")), args);
    }

    @Transactional(readOnly = true)
    public List<AdminDTO.CatalogoAdmin> todos() {
        return consultar("");
    }

    private AdminDTO.CatalogoAdmin uno(String codigo) {
        List<AdminDTO.CatalogoAdmin> l = consultar(" WHERE i.codigo_item = ?", codigo);
        if (l.isEmpty()) throw new RecursoNoEncontradoException("Ítem no encontrado: " + codigo);
        return l.get(0);
    }

    private Long categoriaId(String codigo) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM categorias WHERE codigo = ? AND estado = 'ACTIVO'", Long.class, codigo);
        if (ids.isEmpty()) throw new ReglaNegocioException("La categoría no existe o está inactiva: " + codigo);
        return ids.get(0);
    }

    private static BigDecimal conFactura(AdminDTO.ItemRequest r) {
        return r.precioConFactura() != null ? r.precioConFactura()
                : r.precioBase().multiply(new BigDecimal("1.13")).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional
    public AdminDTO.CatalogoAdmin crear(AdminDTO.ItemRequest r) {
        String codigo = r.codigoItem().trim().toUpperCase();
        Integer existe = jdbc.queryForObject("SELECT COUNT(*) FROM catalogo WHERE codigo_item = ?", Integer.class, codigo);
        if (existe != null && existe > 0) throw new ConflictoException("Ya existe el ítem " + codigo);
        jdbc.update("""
                INSERT INTO catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, costo_produccion_est,
                                      precio_base, precio_con_factura, tiempo_est_prod_dias)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, codigo, categoriaId(r.categoriaCodigo()), r.especificacion().trim(), r.descripcion(),
                r.costoProduccionEst() != null ? r.costoProduccionEst() : BigDecimal.ZERO, r.precioBase(), conFactura(r),
                r.tiempoEstProdDias() != null ? r.tiempoEstProdDias() : 3);
        return uno(codigo);
    }

    @Transactional
    public AdminDTO.CatalogoAdmin actualizar(String codigo, AdminDTO.ItemRequest r) {
        uno(codigo);
        // el código y la categoría no cambian: los pedidos existentes los referencian
        jdbc.update("""
                UPDATE catalogo SET especificacion = ?, descripcion_completa = ?, costo_produccion_est = ?, precio_base = ?,
                       precio_con_factura = ?, tiempo_est_prod_dias = ?, fecha_actualizacion = CURRENT_TIMESTAMP
                WHERE codigo_item = ?
                """, r.especificacion().trim(), r.descripcion(),
                r.costoProduccionEst() != null ? r.costoProduccionEst() : BigDecimal.ZERO, r.precioBase(), conFactura(r),
                r.tiempoEstProdDias() != null ? r.tiempoEstProdDias() : 3, codigo);
        return uno(codigo);
    }

    @Transactional
    public AdminDTO.CatalogoAdmin cambiarEstado(String codigo, String estado) {
        uno(codigo);
        jdbc.update("UPDATE catalogo SET estado = ?, fecha_actualizacion = CURRENT_TIMESTAMP WHERE codigo_item = ?", estado, codigo);
        return uno(codigo);
    }

    @Transactional(readOnly = true)
    public List<AdminDTO.Categoria> categorias() {
        return jdbc.query("""
                SELECT codigo, nombre, unidad_cobro, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural,
                       tarifa_instal_urbano, tarifa_instal_rural FROM categorias WHERE estado = 'ACTIVO' ORDER BY codigo
                """, (rs, n) -> new AdminDTO.Categoria(rs.getString(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4),
                rs.getBigDecimal(5), rs.getBigDecimal(6), rs.getBigDecimal(7), rs.getBigDecimal(8)));
    }

    @Transactional
    public AdminDTO.Categoria guardarTarifas(String codigo, AdminDTO.TarifasRequest t) {
        int n = jdbc.update("""
                UPDATE categorias SET tarifa_solo_hoja = ?, tarifa_barniz_urbano = ?, tarifa_barniz_rural = ?,
                       tarifa_instal_urbano = ?, tarifa_instal_rural = ? WHERE codigo = ?
                """, t.tarifaSoloHoja(), t.tarifaBarnizUrbano(), t.tarifaBarnizRural(), t.tarifaInstalUrbano(),
                t.tarifaInstalRural(), codigo);
        if (n == 0) throw new RecursoNoEncontradoException("Categoría no encontrada: " + codigo);
        return categorias().stream().filter(c -> c.codigo().equals(codigo)).findFirst().orElseThrow();
    }
}
