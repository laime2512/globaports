package com.globaports.backend.dto;

import com.globaports.backend.entity.Pedido;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PedidoResumenDto(String idPedido, String tipoDocumento, LocalDateTime fechaIngreso, String cliente,
                               String ciNit, String vendedor, String estadoActual, String estadoPago, String prioridad,
                               LocalDate fechaEntregaComprometida, Boolean conFactura, BigDecimal totalPedido,
                               BigDecimal totalPagado, BigDecimal saldoPendiente) {

    public static PedidoResumenDto de(Pedido p) {
        return new PedidoResumenDto(p.getIdPedido(), p.getTipoDocumento(), p.getFechaIngreso(),
                p.getNombreClienteSnapshot(), p.getCiNitSnapshot(), p.getVendedor().getNombreCompleto(),
                p.getEstadoActual(), p.getEstadoPago(), p.getPrioridad(), p.getFechaEntregaComprometida(),
                p.getConFactura(), p.getTotalPedido(), p.getTotalPagado(), p.saldo());
    }
}
