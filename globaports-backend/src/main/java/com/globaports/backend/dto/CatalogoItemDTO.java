package com.globaports.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

public record CatalogoItemDTO(
        String codigoItem, String categoriaCodigo, String categoria, String unidadCobro,
        String especificacion, String descripcionCompleta, String materialPrincipal,
        BigDecimal precioBase, BigDecimal precioConFactura,
        Integer tiempoEstProdDias,
        BigDecimal tarifaSoloHoja, BigDecimal tarifaBarnizUrbano, BigDecimal tarifaBarnizRural,
        BigDecimal tarifaInstalUrbano, BigDecimal tarifaInstalRural,
        /** Solo se envía a quien tiene REPORTE_VER / CATALOGO_EDITAR (el costo es información interna). */
        @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal costoProduccionEst) {
}
