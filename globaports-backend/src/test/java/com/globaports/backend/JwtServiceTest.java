package com.globaports.backend;

import com.globaports.backend.config.JwtProperties;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.security.JwtService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET = "una-clave-de-prueba-con-mas-de-32-caracteres-ok";

    private JwtService servicio(String secret, long expMs) {
        return new JwtService(new JwtProperties(secret, expMs));
    }

    @Test
    void tokenValidoRecuperaElUsuarioConSusPermisos() {
        var svc = servicio(SECRET, 60_000);
        var user = new AuthUser(2L, "nramos", "VENTAS", List.of("PEDIDO_CREAR", "PAGO_REGISTRAR"));
        var leido = svc.parsear(svc.generarToken(user)).orElseThrow();
        assertEquals(user, leido);
    }

    @Test
    void tokenManipuladoOExpiradoEsRechazado() {
        var svc = servicio(SECRET, 60_000);
        String token = svc.generarToken(new AuthUser(1L, "gpizarro", "ADMIN", List.of()));
        assertTrue(svc.parsear(token + "x").isEmpty());
        assertTrue(svc.parsear("no.es.un.jwt").isEmpty());
        assertTrue(servicio("otra-clave-distinta-con-mas-de-32-caracteres!!", 60_000).parsear(token).isEmpty());

        var expirado = servicio(SECRET, -1_000);
        assertTrue(expirado.parsear(expirado.generarToken(new AuthUser(1L, "x", "ADMIN", List.of()))).isEmpty());
    }

    @Test
    void claveCortaOVaciaImpideArrancar() {
        assertThrows(IllegalStateException.class, () -> servicio("corta", 1000));
        assertThrows(IllegalStateException.class, () -> servicio("", 1000));
        assertThrows(IllegalStateException.class, () -> servicio(null, 1000));
    }
}
