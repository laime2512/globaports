package com.globaports.backend.dto;

import com.globaports.backend.domain.MetodoPago;
import com.globaports.backend.domain.Prioridad;
import com.globaports.backend.domain.TipoDocumento;
import com.globaports.backend.domain.Zona;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CrearPedidoRequest(
        TipoDocumento tipoDocumento,                    // por defecto PEDIDO
        @NotNull Long clienteId,
        @Size(max = 500) String direccionEntrega,
        Boolean requiereEnvio,
        Boolean conFactura,
        Zona zona,                                      // por defecto URBANO
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal comision,   // monto en Bs, editable
        Boolean redondeo,                               // redondear (subtotal + comisión) a la decena
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal descuentoGlobal,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal costoEnvio,
        Prioridad prioridad,
        LocalDate fechaEntregaComprometida,             // si es null se calcula con el tiempo de producción del catálogo
        @Size(max = 2000) String observacionesGenerales,
        @NotEmpty(message = "Debe incluir al menos un ítem") @Valid List<ItemRequest> items,
        @Valid PagoInicialRequest adelantoInicial) {

    /**
     * Línea del cotizador. Alto/ancho en CENTÍMETROS; solo se exigen las que usa la categoría del ítem
     * (marco: alto y ancho; cubrejunta: alto; zócalo: ancho; resto: alto y ancho). Los datos técnicos
     * (modelo, color, sentido...) son opcionales: se completan en la Planilla al confirmar.
     */
    public record ItemRequest(
            @NotBlank String codigoItem,
            @DecimalMin("0.00") @DecimalMax("100000.00") @Digits(integer = 6, fraction = 2) BigDecimal altoCm,
            @DecimalMin("0.00") @DecimalMax("100000.00") @Digits(integer = 6, fraction = 2) BigDecimal anchoCm,
            @NotNull @Min(1) @Max(1000) Integer cantidad,
            Boolean soloHoja,
            Boolean incluyeBarnizado,
            Boolean incluyeInstalacion,
            @DecimalMin("0.00") @Digits(integer = 6, fraction = 2) BigDecimal muroJambaCm,
            @Size(max = 100) String modeloDiseno,
            @Size(max = 120) String colorAcabado,
            @Size(max = 60) String sentidoApertura,
            @Size(max = 100) String ubicacionAmbiente,
            Boolean incluyeCerradura,
            @Size(max = 150) String detalleHerrajes,
            @Size(max = 2000) String notasTecnicasTaller) {
    }

    public record PagoInicialRequest(
            @NotNull MetodoPago metodoPago,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal monto,
            @Size(max = 80) String referenciaComprobante,
            @Size(max = 80) String bancoOrigen,
            @Size(max = 500) String observaciones) {
    }
}
