package com.globaports.backend.controller;

import com.globaports.backend.dto.BitacoraDto;
import com.globaports.backend.repository.BitacoraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auditoria")
@RequiredArgsConstructor
public class AuditoriaController {

    private final BitacoraRepository bitacoraRepository;

    /** Sin pedidoId devuelve los últimos 200 movimientos de todo el sistema. */
    @GetMapping
    @PreAuthorize("hasAuthority('AUDITORIA_VER')")
    @Transactional(readOnly = true)
    public List<BitacoraDto> listar(@RequestParam(required = false) String pedidoId) {
        var registros = (pedidoId != null && !pedidoId.isBlank())
                ? bitacoraRepository.findByPedidoIdOrderByFechaHoraDesc(pedidoId.trim())
                : bitacoraRepository.findTop200ByOrderByFechaHoraDesc();
        return registros.stream().map(BitacoraDto::de).toList();
    }
}
