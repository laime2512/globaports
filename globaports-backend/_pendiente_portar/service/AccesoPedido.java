package com.globaports.backend.service;

import com.globaports.backend.entity.Pedido;
import com.globaports.backend.exception.ApiException;
import com.globaports.backend.security.AuthUser;
import org.springframework.stereotype.Component;

/** Control de acceso a nivel de REGISTRO (evita que un vendedor lea/modifique pedidos de otro). */
@Component
public class AccesoPedido {

    public void verificar(Pedido pedido, AuthUser user) {
        if (user.tiene("PEDIDO_VER_TODOS")) {
            return;
        }
        if (user.tiene("PEDIDO_VER_PROPIOS") && pedido.getVendedor().getId().equals(user.id())) {
            return;
        }
        throw ApiException.forbidden("No tiene acceso a este pedido");
    }
}
