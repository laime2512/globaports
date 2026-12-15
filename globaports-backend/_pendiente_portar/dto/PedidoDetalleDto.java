package com.globaports.backend.dto;

import com.globaports.backend.entity.Pedido;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoDetalleDto(String idPedido, String tipoDocumento, LocalDateTime fechaIngreso,
                               LocalDate fechaValidezCotizacion, Long clienteId, String cliente, String ciNit,
                               String celular, Long vendedorId, String vendedor, String direccionEntrega,
                               Boolean requiereEnvio, Boolean conFactura, String numeroFactura,
                               BigDecimal subtotalProductos, BigDecimal descuentoGlobal, BigDecimal costoEnvio,
                               BigDecimal totalPedido, BigDecimal totalPagado, BigDecimal saldoPendiente,
                               String estadoPago, String prioridad, LocalDate fechaEntregaComprometida,
                               LocalDateTime fechaInicioProduccion, LocalDateTime fechaFinProduccion,
                               LocalDateTime fechaEntregaReal, String estadoActual, String motivoAnulacion,
                               String observacionesGenerales, List<DetalleItemDto> detalles) {

    public static PedidoDetalleDto de(Pedido p, boolean verCostos) {
        return new PedidoDetalleDto(p.getIdPedido(), p.getTipoDocumento(), p.getFechaIngreso(),
                p.getFechaValidezCotizacion(), p.getCliente().getId(), p.getNombreClienteSnapshot(),
                p.getCiNitSnapshot(), p.getCelularClienteSnapshot(), p.getVendedor().getId(),
                p.getVendedor().getNombreCompleto(), p.getDireccionEntrega(), p.getRequiereEnvio(), p.getConFactura(),
                p.getNumeroFactura(), p.getSubtotalProductos(), p.getDescuentoGlobal(), p.getCostoEnvio(),
                p.getTotalPedido(), p.getTotalPagado(), p.saldo(), p.getEstadoPago(), p.getPrioridad(),
                p.getFechaEntregaComprometida(), p.getFechaInicioProduccion(), p.getFechaFinProduccion(),
                p.getFechaEntregaReal(), p.getEstadoActual(), p.getMotivoAnulacion(), p.getObservacionesGenerales(),
                p.getDetalles().stream().map(d -> DetalleItemDto.de(d, verCostos)).toList());
    }
}
