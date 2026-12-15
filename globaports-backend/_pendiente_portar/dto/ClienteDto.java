package com.globaports.backend.dto;

import com.globaports.backend.entity.Cliente;

import java.time.LocalDateTime;

public record ClienteDto(Long id, String ciNit, String nombres, String apellidoPaterno, String apellidoMaterno,
                         String razonSocial, String nombreCompleto, String celular, String telefonoAlternativo,
                         String email, String direccionObra, String tipoCliente, String estado,
                         LocalDateTime fechaRegistro) {
    public static ClienteDto de(Cliente c) {
        return new ClienteDto(c.getId(), c.getCiNit(), c.getNombres(), c.getApellidoPaterno(), c.getApellidoMaterno(),
                c.getRazonSocial(), c.nombreParaDocumento(), c.getCelular(), c.getTelefonoAlternativo(), c.getEmail(),
                c.getDireccionObra(), c.getTipoCliente(), c.getEstado(), c.getFechaRegistro());
    }
}
