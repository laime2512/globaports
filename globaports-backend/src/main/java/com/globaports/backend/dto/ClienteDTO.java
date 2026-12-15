package com.globaports.backend.dto;

public record ClienteDTO(Long id, String ciNit, String nombres, String apellidoPaterno, String apellidoMaterno,
                         String razonSocial, String nombreCompleto, String celular, String telefonoAlternativo,
                         String email, String direccionObra, String tipoCliente, String estado) {
}
