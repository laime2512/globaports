package com.globaports.backend.dto;

import java.util.List;

/** Todo lo que el frontend necesita tras autenticarse: quién es, su menú dinámico y sus permisos. */
public record SesionDTO(Usuario usuario, List<Menu> menus, List<String> permisos, boolean debeCambiarPassword) {

    public record Usuario(Long id, String username, String nombreCompleto, String rol, String areaAsignada) {
    }

    public record Menu(Long id, String codigo, String etiqueta, String ruta, String icono, Long padreId, Integer orden) {
    }
}
