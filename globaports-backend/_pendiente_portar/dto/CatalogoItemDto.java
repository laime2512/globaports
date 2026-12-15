package com.globaports.backend.dto;

import com.globaports.backend.entity.CatalogoItem;

import java.math.BigDecimal;

/** costoProduccionEst solo se informa a quien puede editar el catálogo. */
public record CatalogoItemDto(String codigoItem, Long categoriaId, String categoriaCodigo, String categoriaNombre,
                              String unidadCobro, String especificacion, String descripcionCompleta,
                              String materialPrincipal, BigDecimal precioBase, BigDecimal precioConFactura,
                              BigDecimal precioBarnizadoUnit, BigDecimal precioInstalacionUnit,
                              Integer tiempoEstProdDias, String estado, BigDecimal costoProduccionEst) {

    public static CatalogoItemDto de(CatalogoItem c, boolean verCosto) {
        return new CatalogoItemDto(c.getCodigoItem(), c.getCategoria().getId(), c.getCategoria().getCodigo(),
                c.getCategoria().getNombre(), c.getCategoria().getUnidadCobro(), c.getEspecificacion(),
                c.getDescripcionCompleta(), c.getMaterialPrincipal(), c.getPrecioBase(), c.getPrecioConFactura(),
                c.getPrecioBarnizadoUnit(), c.getPrecioInstalacionUnit(), c.getTiempoEstProdDias(), c.getEstado(),
                verCosto ? c.getCostoProduccionEst() : null);
    }
}
