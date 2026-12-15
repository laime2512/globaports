package com.globaports.backend.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.List;

/** DTOs de administración de usuarios y roles. */
public final class AdminDTO {
    private AdminDTO() {
    }

    public record Usuario(Long id, String ci, String nombres, String apellidoPaterno, String apellidoMaterno,
                          String nombreCompleto, String username, String email, String telefono, Long rolId,
                          String rol, String areaAsignada, String estado, LocalDateTime ultimoAcceso,
                          LocalDateTime bloqueadoHasta) {
    }

    public record UsuarioRequest(
            @NotBlank @Size(max = 20) String ci,
            @NotBlank @Size(max = 100) String nombres,
            @NotBlank @Size(max = 100) String apellidoPaterno,
            @Size(max = 100) String apellidoMaterno,
            @Email @Size(max = 150) String email,
            @Size(max = 30) String telefono,
            @NotNull Long rolId,
            @NotBlank @Size(max = 120) String areaAsignada,
            /** Solo al crear. */
            @Size(min = 3, max = 60) String username,
            /** Solo al crear (mínimo 8 caracteres). */
            @Size(min = 8, max = 72) String password) {
    }

    public record EstadoRequest(@NotBlank @Pattern(regexp = "ACTIVO|INACTIVO|SUSPENDIDO") String estado) {
    }

    public record ResetPasswordRequest(@NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record Rol(Long id, String codigo, String nombre, String descripcion, String estado,
                      List<String> permisos, List<String> menus) {
    }

    public record Permiso(String codigo, String modulo, String descripcion) {
    }

    public record Menu(String codigo, String etiqueta, String ruta) {
    }

    public record Catalogos(List<Permiso> permisos, List<Menu> menus) {
    }

    public record AccesosRequest(@NotNull List<String> permisos, @NotNull List<String> menus) {
    }

    // ---- catálogo de precios
    public record CatalogoAdmin(String codigoItem, String categoriaCodigo, String categoria, String unidadCobro,
                                String especificacion, String descripcion, java.math.BigDecimal precioBase,
                                java.math.BigDecimal precioConFactura, java.math.BigDecimal costoProduccionEst,
                                Integer tiempoEstProdDias, String estado) {
    }

    public record ItemRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{2,20}", message = "2 a 20 caracteres: letras, números y guion") String codigoItem,
            @NotBlank String categoriaCodigo,
            @NotBlank @Size(max = 180) String especificacion,
            @Size(max = 500) String descripcion,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) java.math.BigDecimal precioBase,
            /** Si va vacío se calcula precio base x 1.13. */
            @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) java.math.BigDecimal precioConFactura,
            @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) java.math.BigDecimal costoProduccionEst,
            @Min(1) @Max(365) Integer tiempoEstProdDias) {
    }

    public record Categoria(String codigo, String nombre, String unidadCobro, java.math.BigDecimal tarifaSoloHoja,
                            java.math.BigDecimal tarifaBarnizUrbano, java.math.BigDecimal tarifaBarnizRural,
                            java.math.BigDecimal tarifaInstalUrbano, java.math.BigDecimal tarifaInstalRural) {
    }

    public record TarifasRequest(
            @NotNull @DecimalMin("0.00") java.math.BigDecimal tarifaSoloHoja,
            @NotNull @DecimalMin("0.00") java.math.BigDecimal tarifaBarnizUrbano,
            @NotNull @DecimalMin("0.00") java.math.BigDecimal tarifaBarnizRural,
            @NotNull @DecimalMin("0.00") java.math.BigDecimal tarifaInstalUrbano,
            @NotNull @DecimalMin("0.00") java.math.BigDecimal tarifaInstalRural) {
    }
}
