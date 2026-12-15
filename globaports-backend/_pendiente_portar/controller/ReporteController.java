package com.globaports.backend.controller;

import com.globaports.backend.security.AuthUser;
import com.globaports.backend.service.ReporteService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReporteController {

    private final ReporteService reporteService;

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyAuthority('PEDIDO_VER_TODOS','PEDIDO_VER_PROPIOS')")
    public Map<String, Object> dashboard(@AuthenticationPrincipal AuthUser user) {
        return reporteService.dashboard(user);
    }

    @GetMapping("/reportes/pedidos")
    @PreAuthorize("hasAuthority('REPORTE_VER')")
    public List<Map<String, Object>> pedidos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String estado) {
        return reporteService.pedidos(desde, hasta, estado);
    }

    @GetMapping("/reportes/recaudacion")
    @PreAuthorize("hasAuthority('REPORTE_VER')")
    public Map<String, Object> recaudacion(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.recaudacion(desde, hasta);
    }
}
