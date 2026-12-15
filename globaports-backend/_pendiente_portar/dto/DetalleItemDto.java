package com.globaports.backend.dto;

import com.globaports.backend.entity.DetallePedido;

import java.math.BigDecimal;

/** costoUnitario va en null salvo que el usuario pueda ver costos (margen = información sensible). */
public record DetalleItemDto(Long id, String codigoItem, String especificacion, String tipoPuerta,
                             String tipoMarcoEspecificacion, String modeloDiseno, String colorAcabado,
                             String sentidoApertura, String ubicacionAmbiente, BigDecimal altoCm, BigDecimal anchoCm,
                             BigDecimal muroJambaCm, Boolean incluyeBarnizado, BigDecimal costoBarnizadoAplicado,
                             Boolean incluyeInstalacion, BigDecimal costoInstalacionAplicado, Boolean incluyeCerradura,
                             String detalleHerrajes, Integer cantidad, BigDecimal areaTotal, BigDecimal precioUnitario,
                             BigDecimal subtotal, BigDecimal costoUnitario, String estadoFabricacionItem,
                             String notasTecnicasTaller) {

    public static DetalleItemDto de(DetallePedido d, boolean verCostos) {
        return new DetalleItemDto(d.getId(), d.getItem().getCodigoItem(), d.getItem().getEspecificacion(),
                d.getTipoPuerta(), d.getTipoMarcoEspecificacion(), d.getModeloDiseno(), d.getColorAcabado(),
                d.getSentidoApertura(), d.getUbicacionAmbiente(), d.getAltoCm(), d.getAnchoCm(), d.getMuroJambaCm(),
                d.getIncluyeBarnizado(), d.getCostoBarnizadoAplicado(), d.getIncluyeInstalacion(),
                d.getCostoInstalacionAplicado(), d.getIncluyeCerradura(), d.getDetalleHerrajes(), d.getCantidad(),
                d.getAreaTotal(), d.getPrecioUnitario(), d.getSubtotal(),
                verCostos ? d.getCostoUnitarioSnapshot() : null, d.getEstadoFabricacionItem(), d.getNotasTecnicasTaller());
    }
}
