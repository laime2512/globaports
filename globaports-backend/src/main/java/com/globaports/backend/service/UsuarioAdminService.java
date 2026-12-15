package com.globaports.backend.service;

import com.globaports.backend.dto.AdminDTO.*;
import com.globaports.backend.exception.ConflictoException;
import com.globaports.backend.exception.RecursoNoEncontradoException;
import com.globaports.backend.exception.ReglaNegocioException;
import com.globaports.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Administración de usuarios, roles, permisos y menús. */
@Service
@RequiredArgsConstructor
public class UsuarioAdminService {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    private static LocalDateTime ts(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }

    private static final RowMapper<Usuario> USUARIO_MAPPER = (rs, i) -> new Usuario(rs.getLong("id"), rs.getString("ci"),
            rs.getString("nombres"), rs.getString("apellido_paterno"), rs.getString("apellido_materno"),
            rs.getString("nombre_completo"), rs.getString("username"), rs.getString("email"), rs.getString("telefono"),
            rs.getLong("rol_id"), rs.getString("rol"), rs.getString("area_asignada"), rs.getString("estado"),
            ts(rs.getTimestamp("ultimo_acceso")), ts(rs.getTimestamp("bloqueado_hasta")));

    private static final String SELECT_USUARIO = """
            SELECT u.id, u.ci, u.nombres, u.apellido_paterno, u.apellido_materno, u.nombre_completo, c.username, u.email,
                   u.telefono, u.rol_id, r.codigo AS rol, u.area_asignada, u.estado, c.ultimo_acceso, c.bloqueado_hasta
            FROM usuarios u JOIN roles r ON r.id = u.rol_id LEFT JOIN usuario_credenciales c ON c.usuario_id = u.id
            """;

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return jdbc.query(SELECT_USUARIO + " ORDER BY u.nombre_completo", USUARIO_MAPPER);
    }

    private Usuario obtener(Long id) {
        List<Usuario> l = jdbc.query(SELECT_USUARIO + " WHERE u.id = ?", USUARIO_MAPPER, id);
        if (l.isEmpty()) throw new RecursoNoEncontradoException("Usuario no encontrado: " + id);
        return l.get(0);
    }

    private static String nombreCompleto(UsuarioRequest r) {
        return (r.nombres().trim() + " " + r.apellidoPaterno().trim()
                + (r.apellidoMaterno() == null || r.apellidoMaterno().isBlank() ? "" : " " + r.apellidoMaterno().trim())).trim();
    }

    private void validarRol(Long rolId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM roles WHERE id = ? AND estado = 'ACTIVO'", Integer.class, rolId);
        if (n == null || n == 0) throw new ReglaNegocioException("El rol indicado no existe o está inactivo");
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    @Transactional
    public Usuario crear(UsuarioRequest r) {
        if (r.username() == null || r.username().isBlank()) throw new ReglaNegocioException("El nombre de usuario es obligatorio");
        if (r.password() == null || r.password().isBlank()) throw new ReglaNegocioException("La contraseña inicial es obligatoria (mínimo 8 caracteres)");
        validarRol(r.rolId());
        Integer dup = jdbc.queryForObject("SELECT COUNT(*) FROM usuario_credenciales WHERE LOWER(username) = LOWER(?)", Integer.class, r.username().trim());
        if (dup != null && dup > 0) throw new ConflictoException("Ya existe el usuario '" + r.username().trim() + "'");
        Integer dupCi = jdbc.queryForObject("SELECT COUNT(*) FROM usuarios WHERE ci = ?", Integer.class, r.ci().trim());
        if (dupCi != null && dupCi > 0) throw new ConflictoException("Ya existe un usuario con CI " + r.ci().trim());

        Long id = jdbc.queryForObject("""
                INSERT INTO usuarios (ci, nombres, apellido_paterno, apellido_materno, nombre_completo, email, telefono, rol_id, area_asignada)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """, Long.class, r.ci().trim(), r.nombres().trim(), r.apellidoPaterno().trim(), vacioANull(r.apellidoMaterno()),
                nombreCompleto(r), vacioANull(r.email()), vacioANull(r.telefono()), r.rolId(), r.areaAsignada().trim());
        jdbc.update("INSERT INTO usuario_credenciales (usuario_id, username, password_hash, debe_cambiar_password) VALUES (?, ?, ?, TRUE)",
                id, r.username().trim(), passwordEncoder.encode(r.password()));
        return obtener(id);
    }

    @Transactional
    public Usuario actualizar(Long id, UsuarioRequest r, AuthUser actor) {
        obtener(id);
        validarRol(r.rolId());
        if (id.equals(actor.userId())) {
            Long rolActual = jdbc.queryForObject("SELECT rol_id FROM usuarios WHERE id = ?", Long.class, id);
            if (!r.rolId().equals(rolActual)) throw new ReglaNegocioException("No puede cambiar su propio rol");
        }
        Integer dupCi = jdbc.queryForObject("SELECT COUNT(*) FROM usuarios WHERE ci = ? AND id <> ?", Integer.class, r.ci().trim(), id);
        if (dupCi != null && dupCi > 0) throw new ConflictoException("Ya existe otro usuario con CI " + r.ci().trim());
        jdbc.update("""
                UPDATE usuarios SET ci = ?, nombres = ?, apellido_paterno = ?, apellido_materno = ?, nombre_completo = ?,
                       email = ?, telefono = ?, rol_id = ?, area_asignada = ?, fecha_actualizacion = CURRENT_TIMESTAMP WHERE id = ?
                """, r.ci().trim(), r.nombres().trim(), r.apellidoPaterno().trim(), vacioANull(r.apellidoMaterno()),
                nombreCompleto(r), vacioANull(r.email()), vacioANull(r.telefono()), r.rolId(), r.areaAsignada().trim(), id);
        return obtener(id);
    }

    @Transactional
    public Usuario cambiarEstado(Long id, String estado, AuthUser actor) {
        obtener(id);
        if (id.equals(actor.userId()) && !"ACTIVO".equals(estado)) throw new ReglaNegocioException("No puede desactivar su propia cuenta");
        jdbc.update("UPDATE usuarios SET estado = ?, fecha_actualizacion = CURRENT_TIMESTAMP WHERE id = ?", estado, id);
        return obtener(id);
    }

    @Transactional
    public void resetPassword(Long id, String nueva) {
        obtener(id);
        int n = jdbc.update("""
                UPDATE usuario_credenciales SET password_hash = ?, debe_cambiar_password = TRUE, intentos_fallidos = 0,
                       bloqueado_hasta = NULL, fecha_cambio_password = CURRENT_TIMESTAMP WHERE usuario_id = ?
                """, passwordEncoder.encode(nueva), id);
        if (n == 0) throw new ReglaNegocioException("El usuario no tiene credenciales registradas");
    }

    // ------------------------------------------------------------------ roles

    @Transactional(readOnly = true)
    public List<Rol> roles() {
        Map<Long, List<String>> permisos = jdbc.query(
                "SELECT rp.rol_id, p.codigo FROM rol_permisos rp JOIN permisos p ON p.id = rp.permiso_id ORDER BY p.codigo",
                rs -> {
                    Map<Long, List<String>> m = new java.util.HashMap<>();
                    while (rs.next()) m.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(rs.getString(2));
                    return m;
                });
        Map<Long, List<String>> menus = jdbc.query(
                "SELECT rm.rol_id, m.codigo FROM rol_menus rm JOIN modulos_menu m ON m.id = rm.menu_id ORDER BY m.orden",
                rs -> {
                    Map<Long, List<String>> m = new java.util.HashMap<>();
                    while (rs.next()) m.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>()).add(rs.getString(2));
                    return m;
                });
        return jdbc.query("SELECT id, codigo, nombre, descripcion, estado FROM roles ORDER BY id",
                (rs, i) -> new Rol(rs.getLong("id"), rs.getString("codigo"), rs.getString("nombre"), rs.getString("descripcion"),
                        rs.getString("estado"), permisos.getOrDefault(rs.getLong("id"), List.of()),
                        menus.getOrDefault(rs.getLong("id"), List.of())));
    }

    @Transactional(readOnly = true)
    public Catalogos catalogos() {
        return new Catalogos(
                jdbc.query("SELECT codigo, modulo, descripcion FROM permisos ORDER BY modulo, codigo",
                        (rs, i) -> new Permiso(rs.getString(1), rs.getString(2), rs.getString(3))),
                jdbc.query("SELECT codigo, etiqueta, ruta_frontend FROM modulos_menu WHERE estado = 'ACTIVO' ORDER BY orden",
                        (rs, i) -> new Menu(rs.getString(1), rs.getString(2), rs.getString(3))));
    }

    /** Reemplaza los permisos y menús de un rol. Los cambios aplican a cada usuario en su próximo inicio de sesión. */
    @Transactional
    public Rol guardarAccesos(Long rolId, AccesosRequest r) {
        List<String> codigoRol = jdbc.queryForList("SELECT codigo FROM roles WHERE id = ?", String.class, rolId);
        if (codigoRol.isEmpty()) throw new RecursoNoEncontradoException("Rol no encontrado: " + rolId);
        if ("ADMIN".equals(codigoRol.get(0))) throw new ReglaNegocioException("El rol ADMIN no se puede modificar");

        jdbc.update("DELETE FROM rol_permisos WHERE rol_id = ?", rolId);
        for (String p : r.permisos().stream().distinct().collect(Collectors.toList())) {
            int n = jdbc.update("INSERT INTO rol_permisos (rol_id, permiso_id) SELECT ?, id FROM permisos WHERE codigo = ?", rolId, p);
            if (n == 0) throw new ReglaNegocioException("Permiso desconocido: " + p);
        }
        jdbc.update("DELETE FROM rol_menus WHERE rol_id = ?", rolId);
        for (String m : r.menus().stream().distinct().collect(Collectors.toList())) {
            int n = jdbc.update("INSERT INTO rol_menus (rol_id, menu_id) SELECT ?, id FROM modulos_menu WHERE codigo = ?", rolId, m);
            if (n == 0) throw new ReglaNegocioException("Menú desconocido: " + m);
        }
        return roles().stream().filter(x -> x.id().equals(rolId)).findFirst().orElseThrow();
    }
}
