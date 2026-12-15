package com.globaports.backend.dto;

import com.globaports.backend.domain.EstadoPago;

import java.math.BigDecimal;

/** Respuesta de registrar/anular un pago: el recibo + cómo quedó el pedido (para refrescar el modal). */
public record PagoResultadoDTO(PagoDTO pago, BigDecimal totalPedido, BigDecimal totalPagado,
                               BigDecimal saldoPendiente, EstadoPago estadoPago) {
}
