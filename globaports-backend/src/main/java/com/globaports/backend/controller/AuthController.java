package com.globaports.backend.controller;

import com.globaports.backend.dto.*;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Sesión actual (menús y permisos vigentes en BD): útil para refrescar el frontend. */
    @GetMapping("/me")
    public SesionDTO me(@AuthenticationPrincipal AuthUser user) {
        return authService.sesionActual(user);
    }

    @PostMapping("/password")
    public ResponseEntity<Void> cambiarPassword(@AuthenticationPrincipal AuthUser user,
                                                @Valid @RequestBody CambiarPasswordRequest request) {
        authService.cambiarPassword(user, request);
        return ResponseEntity.noContent().build();
    }
}
