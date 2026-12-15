package com.globaports.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClienteRequest(
        @NotBlank @Size(max = 30) String ciNit,
        @NotBlank @Size(max = 120) String nombres,
        @Size(max = 100) String apellidoPaterno,
        @Size(max = 100) String apellidoMaterno,
        @Size(max = 200) String razonSocial,
        @NotBlank @Size(max = 30) String celular,
        @Size(max = 30) String telefonoAlternativo,
        @Email @Size(max = 150) String email,
        String direccionObra,
        @Pattern(regexp = "Personal|Empresa|Constructora", message = "Debe ser Personal, Empresa o Constructora")
        String tipoCliente) {
}
