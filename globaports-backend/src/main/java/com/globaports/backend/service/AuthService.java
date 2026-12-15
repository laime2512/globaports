package com.globaports.backend.service;

import com.globaports.backend.domain.EstadoRegistro;
import com.globaports.backend.dto.*;
import com.globaports.backend.entity.ModuloMenu;
import com.globaports.backend.entity.Permiso;
import com.globaports.backend.entity.Usuario;
import com.globaports.backend.entity.UsuarioCredencial;
import com.globaports.backend.exception.RecursoNoEncontradoException;
import com.globaports.backend.exception.ReglaNegocioException;
import com.globaports.backend.repository.UsuarioCredencialRepository;
import com.globaports.backend.repository.UsuarioRepository;
import com.globaports.backend.security.AuthUser;
import com.globaports.backend.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class AuthService {

    private static final String MSG_CREDENCIALES = "Usuario o contraseña incorrectos";
    private static final int MAX_INTENTOS = 5;
    private static final int MINUTOS_BLOQUEO = 15;

    private final UsuarioCredencialRepository credencialRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Hash de relleno: iguala el tiempo de respuesta cuando el usuario no existe (evita enumerar usuarios). */
    private final String hashRelleno;

    public AuthService(UsuarioCredencialRepository credencialRepository, UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.credencialRepository = credencialRepository;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.hashRelleno = passwordEncoder.encode("relleno-anti-enumeracion");
    }

    /**
     * noRollbackFor es CRÍTICO: sin él, al lanzar la excepción por clave incorrecta Spring revierte la
     * transacción y el contador de intentos fallidos / bloqueo NUNCA se guardaba (la protección
     * anti-fuerza-bruta del código original no funcionaba).
     */
    @Transactional(noRollbackFor = AuthenticationException.class)
    public LoginResponse login(LoginRequest req) {
        UsuarioCredencial cred = credencialRepository.findByUsername(req.username().trim()).orElse(null);
        if (cred == null) {
            passwordEncoder.matches(req.password(), hashRelleno);
            throw new BadCredentialsException(MSG_CREDENCIALES);
        }

        LocalDateTime ahora = LocalDateTime.now();
        if (cred.getBloqueadoHasta() != null) {
            if (cred.getBloqueadoHasta().isAfter(ahora)) {
                throw new LockedException("Cuenta bloqueada temporalmente por intentos fallidos. Intente más tarde");
            }
            cred.setBloqueadoHasta(null);       // el bloqueo ya venció: se empieza de cero
            cred.setIntentosFallidos(0);
        }

        if (!passwordEncoder.matches(req.password(), cred.getPasswordHash())) {
            int intentos = cred.getIntentosFallidos() + 1;
            cred.setIntentosFallidos(intentos);
            if (intentos >= MAX_INTENTOS) {
                cred.setBloqueadoHasta(ahora.plusMinutes(MINUTOS_BLOQUEO));
            }
            credencialRepository.save(cred);
            throw new BadCredentialsException(MSG_CREDENCIALES);
        }

        Usuario usuario = cred.getUsuario();
        if (usuario.getEstado() != EstadoRegistro.ACTIVO || usuario.getRol().getEstado() != EstadoRegistro.ACTIVO) {
            throw new DisabledException("El usuario o su rol se encuentra inactivo o suspendido");
        }

        cred.setIntentosFallidos(0);
        cred.setBloqueadoHasta(null);
        cred.setUltimoAcceso(ahora);
        credencialRepository.save(cred);

        SesionDTO sesion = construirSesion(usuario, cred);
        AuthUser authUser = new AuthUser(usuario.getId(), cred.getUsername(), usuario.getRol().getCodigo(), sesion.permisos());
        return new LoginResponse(jwtService.generarToken(authUser), "Bearer", jwtService.getExpirationMs(), sesion);
    }

    @Transactional(readOnly = true)
    public SesionDTO sesionActual(AuthUser user) {
        Usuario usuario = usuarioRepository.findById(user.userId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        UsuarioCredencial cred = credencialRepository.findById(usuario.getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Credenciales no encontradas"));
        return construirSesion(usuario, cred);
    }

    @Transactional
    public void cambiarPassword(AuthUser user, CambiarPasswordRequest req) {
        UsuarioCredencial cred = credencialRepository.findById(user.userId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Credenciales no encontradas"));
        if (!passwordEncoder.matches(req.actual(), cred.getPasswordHash())) {
            throw new ReglaNegocioException("La contraseña actual es incorrecta");
        }
        if (passwordEncoder.matches(req.nueva(), cred.getPasswordHash())) {
            throw new ReglaNegocioException("La nueva contraseña debe ser distinta de la actual");
        }
        cred.setPasswordHash(passwordEncoder.encode(req.nueva()));
        cred.setDebeCambiarPassword(false);
        cred.setFechaCambioPassword(LocalDateTime.now());
        credencialRepository.save(cred);
    }

    private SesionDTO construirSesion(Usuario usuario, UsuarioCredencial cred) {
        List<String> permisos = usuario.getRol().getPermisos().stream()
                .map(Permiso::getCodigo).sorted().toList();

        List<SesionDTO.Menu> menus = usuario.getRol().getMenus().stream()
                .filter(m -> m.getEstado() == EstadoRegistro.ACTIVO)
                .sorted(Comparator.comparing(ModuloMenu::getOrden))
                .map(m -> new SesionDTO.Menu(m.getId(), m.getCodigo(), m.getEtiqueta(), m.getRutaFrontend(),
                        m.getIcono(), m.getPadreId(), m.getOrden()))
                .toList();

        return new SesionDTO(
                new SesionDTO.Usuario(usuario.getId(), cred.getUsername(), usuario.getNombreCompleto(),
                        usuario.getRol().getCodigo(), usuario.getAreaAsignada()),
                menus, permisos, Boolean.TRUE.equals(cred.getDebeCambiarPassword()));
    }
}
