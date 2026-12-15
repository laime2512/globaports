package com.globaports.backend.controller;

import com.globaports.backend.domain.EstadoPedido;
import com.globaports.backend.domain.TipoDocumento;
import com.globaports.backend.dto.*;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.service.PagoService;
import com.globaports.backend.service.PedidoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidoService;
    private final PagoService pagoService;

    /** GET /api/pedidos?estado=EN_PRODUCCION&tipo=PEDIDO&q=alarcon&page=0&size=20 */
    @GetMapping
    @PreAuthorize("hasAnyAuthority('PEDIDO_VER_TODOS','PEDIDO_VER_PROPIOS')")
    public PaginaDTO<PedidoResumenDTO> listar(@AuthenticationPrincipal AuthUser user,
                                         @RequestParam(required = false) EstadoPedido estado,
                                         @RequestParam(required = false) TipoDocumento tipo,
                                         @RequestParam(required = false) String q,
                                         @PageableDefault(size = 20, sort = "fechaIngreso", direction = Sort.Direction.DESC)
                                         Pageable pageable) {
        return pedidoService.listar(user, estado, tipo, q, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('PEDIDO_VER_TODOS','PEDIDO_VER_PROPIOS')")
    public PedidoDetalleDTO obtener(@PathVariable String id, @AuthenticationPrincipal AuthUser user) {
        return pedidoService.obtener(id, user);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PEDIDO_CREAR')")
    public ResponseEntity<PedidoDetalleDTO> crear(@Valid @RequestBody CrearPedidoRequest request,
                                                  @AuthenticationPrincipal AuthUser user) {
        PedidoDetalleDTO creado = pedidoService.crear(request, user);
        URI uri = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.idPedido()).toUri();
        return ResponseEntity.created(uri).body(creado);
    }

    /** Cotización -> Pedido (atajo de PATCH estado=INGRESO). */
    @PostMapping("/{id}/convertir")
    @PreAuthorize("hasAuthority('PEDIDO_CREAR')")
    public PedidoDetalleDTO convertir(@PathVariable String id, @AuthenticationPrincipal AuthUser user) {
        return pedidoService.cambiarEstado(id,
                new CambiarEstadoRequest(EstadoPedido.INGRESO, "Cotización convertida en pedido"), user);
    }

    /** Planilla de confirmación (medidas finales + detalle por ítem). */
    @PutMapping("/{id}/planilla")
    @PreAuthorize("hasAuthority('PEDIDO_CREAR')")
    public PedidoDetalleDTO planilla(@PathVariable String id, @Valid @RequestBody PlanillaRequest request,
                                     @AuthenticationPrincipal AuthUser user) {
        return pedidoService.guardarPlanilla(id, request, user);
    }

    /** El permiso exacto depende del estado destino; lo valida el servicio con la máquina de estados. */
    @PatchMapping("/{id}/estado")
    public PedidoDetalleDTO cambiarEstado(@PathVariable String id,
                                          @Valid @RequestBody CambiarEstadoRequest request,
                                          @AuthenticationPrincipal AuthUser user) {
        return pedidoService.cambiarEstado(id, request, user);
    }

    @GetMapping("/{id}/bitacora")
    @PreAuthorize("hasAnyAuthority('PEDIDO_VER_TODOS','PEDIDO_VER_PROPIOS')")
    public List<BitacoraDTO> bitacora(@PathVariable String id, @AuthenticationPrincipal AuthUser user) {
        return pedidoService.bitacora(id, user);
    }

    @GetMapping("/{id}/pagos")
    @PreAuthorize("hasAnyAuthority('PEDIDO_VER_TODOS','PEDIDO_VER_PROPIOS')")
    public List<PagoDTO> pagos(@PathVariable String id, @AuthenticationPrincipal AuthUser user) {
        return pagoService.listarPorPedido(id, user);
    }
}
