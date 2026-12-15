package com.globaports.backend.controller;

import com.globaports.backend.dto.ClienteDTO;
import com.globaports.backend.dto.ClienteRequest;
import com.globaports.backend.service.ClienteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService service;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('CLIENTE_GESTIONAR','PEDIDO_CREAR')")
    public List<ClienteDTO> buscar(@RequestParam(required = false) String q) {
        return service.buscar(q);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('CLIENTE_GESTIONAR','PEDIDO_CREAR')")
    public ClienteDTO obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CLIENTE_GESTIONAR')")
    public ResponseEntity<ClienteDTO> crear(@Valid @RequestBody ClienteRequest request) {
        ClienteDTO creado = service.crear(request);
        URI uri = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(uri).body(creado);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CLIENTE_GESTIONAR')")
    public ClienteDTO actualizar(@PathVariable Long id, @Valid @RequestBody ClienteRequest request) {
        return service.actualizar(id, request);
    }
}
