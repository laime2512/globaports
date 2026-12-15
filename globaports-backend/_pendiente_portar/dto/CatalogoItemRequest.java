package com.globaports.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CatalogoItemRequest(
        @NotBlank @Pattern(regexp = "[A-Z0-9_-]{3,20}", message = "Código de 3 a 20 caracteres: mayúsculas, números, - o _") String codigoItem,
        @NotNull Long categoriaId,
        @NotBlank @Size(max = 180) String especificacion,
        @Size(max = 2000) String descripcionCompleta,
        @Size(max = 80) String materialPrincipal,
        @NotNull @DecimalMin("0.00") BigDecimal costoProduccionEst,
        @NotNull @DecimalMin("0.00") BigDecimal precioBase,
        @NotNull @DecimalMin("0.00") BigDecimal precioConFactura,
        @NotNull @DecimalMin("0.00") BigDecimal precioBarnizadoUnit,
        @NotNull @DecimalMin("0.00") BigDecimal precioInstalacionUnit,
        @NotNull @Min(1) Integer tiempoEstProdDias) {
}
