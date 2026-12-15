package com.globaports.backend.dto;

import com.globaports.backend.entity.ModuloMenu;

public record MenuDto(Long id, String codigo, String etiqueta, String ruta, String icono, Long padreId, Integer orden) {
    public static MenuDto de(ModuloMenu m) {
        return new MenuDto(m.getId(), m.getCodigo(), m.getEtiqueta(), m.getRutaFrontend(), m.getIcono(), m.getPadreId(), m.getOrden());
    }
}
