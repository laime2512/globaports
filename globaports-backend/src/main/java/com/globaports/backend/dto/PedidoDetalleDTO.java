package com.globaports.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.globaports.backend.domain.*;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Builder
public record PedidoDetalleDTO(
        String idPedido, TipoDocumento tipoDocumento, LocalDateTime fechaIngreso, LocalDate fechaValidezCotizacion,
        Long vendedorId, String vendedor, Long clienteId, String cliente, String ciNit, String celular,
        String direccionEntrega, Boolean requiereEnvio, Boolean conFactura, String numeroFactura,
        Zona zona, BigDecimal comision, Boolean redondeo, Boolean planillaConfirmada,
        BigDecimal subtotalProductos, BigDecimal descuentoGlobal, BigDecimal costoEnvio, BigDecimal totalPedido,
        BigDecimal totalPagado, BigDecimal saldoPendiente, EstadoPago estadoPago, Prioridad prioridad,
        LocalDate fechaEntregaComprometida, LocalDateTime fechaInicioProduccion, LocalDateTime fechaFinProduccion,
        LocalDateTime fechaEntregaReal, EstadoPedido estadoActual, String motivoAnulacion, String observacionesGenerales,
        /** Estados a los que ESTE usuario puede mover el pedido ahora (para habilitar botones en el frontend). */
        List<EstadoPedido> accionesDisponibles,
        List<Detalle> detalles) {

    @Builder
    public record Detalle(
            Long id, String codigoItem, String categoriaCodigo, String unidadCobro, String especificacionItem, String tipoPuerta, String tipoMarcoEspecificacion,
            String modeloDiseno, String colorAcabado, String sentidoApertura, String ubicacionAmbiente,
            BigDecimal altoCm, BigDecimal anchoCm, BigDecimal espesorHojaMm, BigDecimal muroJambaCm,
            Boolean soloHoja, BigDecimal descuentoSoloHoja, BigDecimal precioMedida,
            Boolean incluyeBarnizado, BigDecimal costoBarnizadoAplicado,
            Boolean incluyeInstalacion, BigDecimal costoInstalacionAplicado,
            Boolean incluyeCerradura, String detalleHerrajes,
            Integer cantidad, BigDecimal medida, BigDecimal precioUnitario, BigDecimal subtotal,
            EstadoFabricacionItem estadoFabricacionItem, String notasTecnicasTaller,
            @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal costoUnitarioSnapshot) {
    }
}
