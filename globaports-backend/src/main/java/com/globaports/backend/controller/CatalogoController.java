package com.globaports.backend.controller;

import com.globaports.backend.dto.CatalogoItemDTO;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.service.CatalogoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/catalogo")
@RequiredArgsConstructor
public class CatalogoController {

    private final CatalogoService service;
    private final com.globaports.backend.service.CatalogoAdminService admin;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('CATALOGO_VER','CATALOGO_EDITAR')")
    public List<CatalogoItemDTO> listar(@AuthenticationPrincipal AuthUser user) {
        return service.listarActivos(user);
    }

    // ---- administración (permiso CATALOGO_EDITAR)

    @GetMapping("/todos")
    @PreAuthorize("hasAuthority('CATALOGO_EDITAR')")
    public List<com.globaports.backend.dto.AdminDTO.CatalogoAdmin> todos() {
        return admin.todos();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CATALOGO_EDITAR')")
    public org.springframework.http.ResponseEntity<com.globaports.backend.dto.AdminDTO.CatalogoAdmin> crear(
            @jakarta.validation.Valid @RequestBody com.globaports.backend.dto.AdminDTO.ItemRequest request) {
        return org.springframework.http.ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).body(admin.crear(request));
    }

    @PutMapping("/{codigo}")
    @PreAuthorize("hasAuthority('CATALOGO_EDITAR')")
    public com.globaports.backend.dto.AdminDTO.CatalogoAdmin actualizar(@PathVariable String codigo,
            @jakarta.validation.Valid @RequestBody com.globaports.backend.dto.AdminDTO.ItemRequest request) {
        return admin.actualizar(codigo, request);
    }

    @PatchMapping("/{codigo}/estado")
    @PreAuthorize("hasAuthority('CATALOGO_EDITAR')")
    public com.globaports.backend.dto.AdminDTO.CatalogoAdmin estado(@PathVariable String codigo,
            @jakarta.validation.Valid @RequestBody com.globaports.backend.dto.AdminDTO.EstadoRequest request) {
        return admin.cambiarEstado(codigo, "INACTIVO".equals(request.estado()) ? "INACTIVO" : "ACTIVO");
    }

    @GetMapping("/categorias")
    @PreAuthorize("hasAnyAuthority('CATALOGO_VER','CATALOGO_EDITAR')")
    public List<com.globaports.backend.dto.AdminDTO.Categoria> categorias() {
        return admin.categorias();
    }

    @PutMapping("/categorias/{codigo}/tarifas")
    @PreAuthorize("hasAuthority('CATALOGO_EDITAR')")
    public com.globaports.backend.dto.AdminDTO.Categoria tarifas(@PathVariable String codigo,
            @jakarta.validation.Valid @RequestBody com.globaports.backend.dto.AdminDTO.TarifasRequest request) {
        return admin.guardarTarifas(codigo, request);
    }
}
