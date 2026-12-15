package com.globaports.backend.dto;

import com.globaports.backend.domain.MetodoPago;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record RegistrarPagoRequest(
        @NotBlank String pedidoId,
        @NotNull MetodoPago metodoPago,
        @NotNull @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
        @Digits(integer = 10, fraction = 2) BigDecimal monto,
        @Size(max = 80) String referenciaComprobante,
        @Size(max = 80) String bancoOrigen,
        @Size(max = 500) String observaciones) {
}
