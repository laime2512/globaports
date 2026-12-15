package com.globaports.backend.controller;

import com.globaports.backend.dto.ColaProduccionDto;
import com.globaports.backend.dto.EtapaDto;
import com.globaports.backend.dto.EtapaRequest;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.service.ProduccionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/produccion")
@RequiredArgsConstructor
public class ProduccionController {

    private final ProduccionService produccionService;

    @GetMapping("/cola")
    @PreAuthorize("hasAnyAuthority('PRODUCCION_GESTIONAR_ETAPAS','PEDIDO_VER_TODOS')")
    public List<ColaProduccionDto> cola() {
        return produccionService.cola();
    }

    @GetMapping("/pedidos/{pedidoId}/etapas")
    @PreAuthorize("hasAnyAuthority('PRODUCCION_GESTIONAR_ETAPAS','PEDIDO_VER_TODOS')")
    public List<EtapaDto> etapas(@PathVariable String pedidoId) {
        return produccionService.etapasDePedido(pedidoId);
    }

    @PatchMapping("/etapas/{id}")
    @PreAuthorize("hasAuthority('PRODUCCION_GESTIONAR_ETAPAS')")
    public EtapaDto actualizarEtapa(@PathVariable Long id,
                                    @Valid @RequestBody EtapaRequest request,
                                    @AuthenticationPrincipal AuthUser user) {
        return produccionService.actualizarEtapa(id, request, user);
    }
}
