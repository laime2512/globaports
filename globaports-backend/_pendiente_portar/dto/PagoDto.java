package com.globaports.backend.dto;

import com.globaports.backend.entity.PedidoPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoDto(Long id, String codigoRecibo, String pedidoId, LocalDateTime fechaPago, String tipoPago,
                      String metodoPago, BigDecimal monto, String referenciaComprobante, String bancoOrigen,
                      String cobradoPor, String estadoRecibo, String motivoAnulacion, String observaciones) {

    public static PagoDto de(PedidoPago p) {
        return new PagoDto(p.getId(), p.getCodigoRecibo(), p.getPedidoId(), p.getFechaPago(), p.getTipoPago(),
                p.getMetodoPago(), p.getMonto(), p.getReferenciaComprobante(), p.getBancoOrigen(),
                p.getUsuarioCobro().getNombreCompleto(), p.getEstadoRecibo(), p.getMotivoAnulacion(), p.getObservaciones());
    }
}
