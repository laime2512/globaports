package com.globaports.backend.security;

import java.util.List;

/** Usuario autenticado (principal) reconstruido desde el JWT en cada petición. */
public record AuthUser(Long userId, String username, String rol, List<String> permisos) {

    public boolean tiene(String permiso) {
        return permisos.contains(permiso);
    }

    public boolean esAdmin() {
        return "ADMIN".equals(rol);
    }
}
