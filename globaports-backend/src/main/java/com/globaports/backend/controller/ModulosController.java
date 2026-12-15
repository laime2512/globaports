package com.globaports.backend.controller;

import com.globaports.backend.dto.AdminDTO;
import com.globaports.backend.dto.ConsultasDTO;
import com.globaports.backend.dto.PaginaDTO;
import com.globaports.backend.dto.ProduccionDTO;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.service.ConsultaService;
import com.globaports.backend.service.ProduccionService;
import com.globaports.backend.service.UsuarioAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Dashboard, producción, caja, reportes, auditoría y administración de usuarios/roles. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ModulosController {

    private final ConsultaService consultas;
    private final ProduccionService produccion;
    private final UsuarioAdminService admin;

    // ---- dashboard
    @GetMapping("/dashboard")
    public ConsultasDTO.Dashboard dashboard(@AuthenticationPrincipal AuthUser user) {
        return consultas.dashboard(user);
    }

    // ---- producción
    @GetMapping("/produccion/cola")
    @PreAuthorize("hasAnyAuthority('PRODUCCION_GESTIONAR_ETAPAS','PEDIDO_VER_TODOS')")
    public List<ProduccionDTO.Cola> cola() {
        return produccion.cola();
    }

    // ---- caja
    @GetMapping("/caja/pagos")
    @PreAuthorize("hasAnyAuthority('PAGO_REGISTRAR','REPORTE_VER')")
    public ConsultasDTO.Caja caja(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                  @RequestParam(required = false) String metodo,
                                  @RequestParam(required = false) String estado) {
        return consultas.caja(desde, hasta, metodo, estado);
    }

    @GetMapping("/caja/por-cobrar")
    @PreAuthorize("hasAnyAuthority('PAGO_REGISTRAR','REPORTE_VER')")
    public List<ConsultasDTO.PorCobrar> porCobrar(@AuthenticationPrincipal AuthUser user) {
        return consultas.porCobrar(user);
    }

    // ---- reportes
    @GetMapping("/reportes/pedidos")
    @PreAuthorize("hasAuthority('REPORTE_VER')")
    public List<ConsultasDTO.ReportePedido> reportePedidos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String estado) {
        return consultas.reportePedidos(desde, hasta, estado);
    }

    // ---- auditoría
    @GetMapping("/auditoria/bitacora")
    @PreAuthorize("hasAnyAuthority('REPORTE_VER','USUARIO_GESTIONAR')")
    public PaginaDTO<ConsultasDTO.BitacoraFila> bitacora(
            @RequestParam(required = false) String pedidoId,
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return consultas.bitacora(pedidoId, usuario, desde, hasta, page, size);
    }

    @GetMapping("/auditoria/resumen")
    @PreAuthorize("hasAnyAuthority('REPORTE_VER','USUARIO_GESTIONAR')")
    public ConsultasDTO.ResumenBitacora resumenBitacora(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return consultas.resumenBitacora(desde, hasta);
    }

    // ---- usuarios y roles
    @GetMapping("/usuarios")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public List<AdminDTO.Usuario> usuarios() {
        return admin.listar();
    }

    @PostMapping("/usuarios")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public ResponseEntity<AdminDTO.Usuario> crearUsuario(@Valid @RequestBody AdminDTO.UsuarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(admin.crear(request));
    }

    @PutMapping("/usuarios/{id}")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public AdminDTO.Usuario actualizarUsuario(@PathVariable Long id, @Valid @RequestBody AdminDTO.UsuarioRequest request,
                                              @AuthenticationPrincipal AuthUser user) {
        return admin.actualizar(id, request, user);
    }

    @PatchMapping("/usuarios/{id}/estado")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public AdminDTO.Usuario estadoUsuario(@PathVariable Long id, @Valid @RequestBody AdminDTO.EstadoRequest request,
                                          @AuthenticationPrincipal AuthUser user) {
        return admin.cambiarEstado(id, request.estado(), user);
    }

    @PostMapping("/usuarios/{id}/reset-password")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody AdminDTO.ResetPasswordRequest request) {
        admin.resetPassword(id, request.password());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public List<AdminDTO.Rol> roles() {
        return admin.roles();
    }

    @GetMapping("/roles/catalogos")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public AdminDTO.Catalogos catalogos() {
        return admin.catalogos();
    }

    @PutMapping("/roles/{id}/accesos")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public AdminDTO.Rol accesos(@PathVariable Long id, @Valid @RequestBody AdminDTO.AccesosRequest request) {
        return admin.guardarAccesos(id, request);
    }
}
