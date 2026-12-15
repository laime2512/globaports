package com.globaports.backend.service;

import com.globaports.backend.entity.Pedido;
import com.globaports.backend.security.AuthUser;
import org.springframework.security.access.AccessDeniedException;

/**
 * Regla de visibilidad (antes cualquier usuario autenticado podía leer CUALQUIER pedido por ID):
 *  - PEDIDO_VER_TODOS   -> ve todos
 *  - PEDIDO_VER_PROPIOS -> solo los que él registró como vendedor
 */
public final class PedidoAcceso {

    private PedidoAcceso() {
    }

    public static void verificar(Pedido p, AuthUser user) {
        if (user.tiene("PEDIDO_VER_TODOS")) return;
        if (user.tiene("PEDIDO_VER_PROPIOS") && p.getVendedor().getId().equals(user.userId())) return;
        throw new AccessDeniedException("No tiene acceso a este pedido");
    }
}
