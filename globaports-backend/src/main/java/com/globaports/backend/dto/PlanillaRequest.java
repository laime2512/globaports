package com.globaports.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Planilla de confirmación (hoja "Planilla" del Excel): medidas finales de obra y detalle de cada ítem.
 * Si cambian las medidas, el servidor recalcula precios y totales.
 */
public record PlanillaRequest(
        /** true = deja la planilla confirmada (requisito para convertir la cotización en pedido). */
        boolean confirmar,
        @NotEmpty @Valid List<ItemPlanilla> items) {

    public record ItemPlanilla(
            @NotNull Long detalleId,
            @DecimalMin("0.00") @DecimalMax("100000.00") @Digits(integer = 6, fraction = 2) BigDecimal altoCm,
            @DecimalMin("0.00") @DecimalMax("100000.00") @Digits(integer = 6, fraction = 2) BigDecimal anchoCm,
            @DecimalMin("0.00") @Digits(integer = 6, fraction = 2) BigDecimal muroJambaCm,
            @Size(max = 100) String modeloDiseno,
            @Size(max = 120) String colorAcabado,
            @Size(max = 60) String sentidoApertura,
            @Size(max = 100) String ubicacionAmbiente,
            Boolean incluyeCerradura,
            @Size(max = 150) String detalleHerrajes,
            /** Columna "DETALLE" de la planilla. */
            @Size(max = 2000) String notasTecnicasTaller) {
    }
}
