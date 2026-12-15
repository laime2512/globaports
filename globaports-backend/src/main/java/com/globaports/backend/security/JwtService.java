package com.globaports.backend.security;

import com.globaports.backend.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(JwtProperties props) {
        byte[] bytes = props.secret() == null ? new byte[0] : props.secret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                "app.jwt.secret debe tener al menos 32 caracteres. Define la variable de entorno JWT_SECRET.");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.expirationMs = props.expirationMs();
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public String generarToken(AuthUser user) {
        Date ahora = new Date();
        return Jwts.builder()
                .subject(user.username())
                .claim("uid", user.userId())
                .claim("rol", user.rol())
                .claim("permisos", user.permisos())
                .issuedAt(ahora)
                .expiration(new Date(ahora.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    /** Devuelve el usuario si el token es válido (firma + expiración), vacío en cualquier otro caso. */
    public Optional<AuthUser> parsear(String token) {
        try {
            Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            Number uid = c.get("uid", Number.class);
            String rol = c.get("rol", String.class);
            List<?> raw = c.get("permisos", List.class);
            if (uid == null || rol == null || c.getSubject() == null) {
                return Optional.empty();
            }
            List<String> permisos = raw == null ? List.of() : raw.stream().map(String::valueOf).toList();
            return Optional.of(new AuthUser(uid.longValue(), c.getSubject(), rol, permisos));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
