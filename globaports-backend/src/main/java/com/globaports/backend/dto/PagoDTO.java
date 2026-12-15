package com.globaports.backend.dto;

import com.globaports.backend.domain.EstadoRecibo;
import com.globaports.backend.domain.MetodoPago;
import com.globaports.backend.domain.TipoPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoDTO(Long id, String codigoRecibo, String pedidoId, LocalDateTime fechaPago, TipoPago tipoPago,
                      MetodoPago metodoPago, BigDecimal monto, String referenciaComprobante, String bancoOrigen,
                      String cobradoPor, EstadoRecibo estadoRecibo, String motivoAnulacion, String observaciones) {
}
