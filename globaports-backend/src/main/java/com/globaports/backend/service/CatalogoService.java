package com.globaports.backend.service;

import com.globaports.backend.domain.EstadoRegistro;
import com.globaports.backend.dto.CatalogoItemDTO;
import com.globaports.backend.mapper.DtoMapper;
import com.globaports.backend.repository.CatalogoRepository;
import com.globaports.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CatalogoService {

    private final CatalogoRepository repository;

    @Transactional(readOnly = true)
    public List<CatalogoItemDTO> listarActivos(AuthUser user) {
        boolean verCostos = user.tiene("REPORTE_VER") || user.tiene("CATALOGO_EDITAR");
        return repository.findByEstadoOrderByCodigoItem(EstadoRegistro.ACTIVO).stream()
                .map(i -> DtoMapper.catalogo(i, verCostos)).toList();
    }
}
