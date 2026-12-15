package com.globaports.backend.controller;

import com.globaports.backend.dto.AnularPagoRequest;
import com.globaports.backend.dto.PagoResultadoDTO;
import com.globaports.backend.dto.RegistrarPagoRequest;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.service.PagoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pagos")
@RequiredArgsConstructor
public class PagoController {

    private final PagoService pagoService;

    @PostMapping
    @PreAuthorize("hasAuthority('PAGO_REGISTRAR')")
    public ResponseEntity<PagoResultadoDTO> registrar(@Valid @RequestBody RegistrarPagoRequest request,
                                                      @AuthenticationPrincipal AuthUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pagoService.registrar(request, user));
    }

    @PostMapping("/{id}/anular")
    @PreAuthorize("hasAuthority('PAGO_ANULAR')")
    public PagoResultadoDTO anular(@PathVariable Long id, @Valid @RequestBody AnularPagoRequest request,
                                   @AuthenticationPrincipal AuthUser user) {
        return pagoService.anular(id, request, user);
    }
}
