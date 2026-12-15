package com.globaports.backend.dto;

import com.globaports.backend.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PedidoResumenDTO(
        String idPedido, TipoDocumento tipoDocumento, LocalDateTime fechaIngreso,
        LocalDate fechaEntregaComprometida, EstadoPedido estadoActual, EstadoPago estadoPago, Prioridad prioridad,
        String cliente, String ciNit, String vendedor, Boolean conFactura,
        BigDecimal totalPedido, BigDecimal totalPagado, BigDecimal saldoPendiente) {
}
