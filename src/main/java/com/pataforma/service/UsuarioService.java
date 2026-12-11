package com.pataforma.service;

import java.sql.PreparedStatement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pataforma.common.ApiException;
import com.pataforma.common.Binds;
import com.pataforma.common.OracleErrors;
import com.pataforma.common.Rows;
import com.pataforma.common.Unicidad;
import com.pataforma.security.JwtService;

@Service
public class UsuarioService {

    private final JdbcTemplate jdbc;
    private final JwtService jwtService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);

    public UsuarioService(JdbcTemplate jdbc, JwtService jwtService) {
        this.jdbc = jdbc;
        this.jwtService = jwtService;
    }

    @Transactional
    public void crear(Map<String, Object> b) {
        validarUnicos(b.get("dni"), b.get("correo"), null);
        Object password = b.get("password");
        String hash = encoder.encode(password == null ? null : password.toString());

        String[] valores = {
                texto(b.get("dni")), texto(b.get("nombres")), texto(b.get("apellidos")),
                texto(b.get("telefono")), texto(b.get("direccion")), texto(b.get("correo")), hash
        };
        String sql = """
                INSERT INTO usuarios (dni, nombres, apellidos, telefono, direccion, correo, password_hash, estado)
                VALUES (?, ?, ?, ?, ?, ?, ?, 1)
                """;

        KeyHolder keys = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, new String[] { "ID_USUARIO" });
                for (int i = 0; i < valores.length; i++) {
                    ps.setString(i + 1, valores[i]);
                }
                return ps;
            }, keys);
        } catch (DataAccessException e) {
            if (OracleErrors.esUnico(e)) {
                throw new ApiException(400, "El DNI o el correo ya está registrado");
            }
            throw e;
        }

        Number idGenerado = keys.getKey();
        long idUsuario = (idGenerado != null)
                ? idGenerado.longValue()
                : jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo = ?", Long.class,
                        b.get("correo"));

        for (Object idRol : Binds.lista(b.get("rolesSeleccionados"))) {
            jdbc.update("INSERT INTO usuario_rol (id_usuario, id_rol) VALUES (?, ?)", idUsuario, idRol);
        }
    }

    public List<Map<String, Object>> listar() {
        String sql = """
                SELECT u.id_usuario, u.dni, u.nombres, u.apellidos, u.correo, u.telefono, u.direccion, u.estado,
                       LISTAGG(r.nombre, ', ') WITHIN GROUP (ORDER BY r.nombre) as roles,
                       LISTAGG(TO_CHAR(r.id_rol), ',') WITHIN GROUP (ORDER BY r.nombre) as id_roles
                FROM usuarios u
                LEFT JOIN usuario_rol ur ON u.id_usuario = ur.id_usuario
                LEFT JOIN roles r ON ur.id_rol = r.id_rol
                GROUP BY u.id_usuario, u.dni, u.nombres, u.apellidos, u.correo, u.telefono, u.direccion, u.estado
                """;
        return Rows.query(jdbc, sql);
    }

    public Map<String, Object> login(Map<String, Object> b) {
        Object correo = b.get("correo");
        Object password = b.get("password");

        String sql = """
                SELECT u.id_usuario, u.nombres, u.apellidos, u.password_hash, u.estado,
                       LISTAGG(r.nombre, ', ') WITHIN GROUP (ORDER BY r.nombre) as roles
                FROM usuarios u
                LEFT JOIN usuario_rol ur ON u.id_usuario = ur.id_usuario
                LEFT JOIN roles r ON ur.id_rol = r.id_rol
                WHERE u.correo = ?
                GROUP BY u.id_usuario, u.nombres, u.apellidos, u.password_hash, u.estado
                """;
        List<Map<String, Object>> filas = Rows.query(jdbc, sql, correo);
        if (filas.isEmpty()) {
            throw new ApiException(401, "Correo o contraseña incorrectos");
        }
        Map<String, Object> u = filas.get(0);

        // Cuenta desactivada (estado = 0): se bloquea antes de revisar la contraseña
        Object estado = u.get("ESTADO");
        if (estado instanceof Number n && n.intValue() == 0) {
            throw new ApiException(403, "Su cuenta ha sido desactivada. Contacte al administrador.");
        }

        String hash = (String) u.get("PASSWORD_HASH");
        boolean valida = hash != null
                && encoder.matches(password == null ? null : password.toString(), hash);
        if (!valida) {
            throw new ApiException(401, "Correo o contraseña incorrectos");
        }

        Long id = ((Number) u.get("ID_USUARIO")).longValue();
        String roles = (String) u.get("ROLES");
        String token = jwtService.generar(id, roles);

        Map<String, Object> usuario = new LinkedHashMap<>();
        usuario.put("id", id);
        usuario.put("nombres", u.get("NOMBRES"));
        usuario.put("apellidos", u.get("APELLIDOS"));
        usuario.put("roles", roles);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("mensaje", "Login exitoso");
        respuesta.put("token", token);
        respuesta.put("usuario", usuario);
        return respuesta;
    }

    public void actualizarPerfil(Map<String, Object> b) {
        Long id = Unicidad.aLong(b.get("id_usuario"));
        if (Unicidad.existe(jdbc, "usuarios", "id_usuario", "correo", b.get("correo"), id, true)) {
            throw new ApiException(400, "El correo ya está registrado");
        }
        int filas = jdbc.update("UPDATE usuarios SET telefono = ?, correo = ? WHERE id_usuario = ?",
                b.get("telefono"), b.get("correo"), b.get("id_usuario"));
        if (filas == 0) {
            throw new ApiException(404, "Usuario no encontrado");
        }
    }

    @Transactional
    public void actualizarRoles(long id, Map<String, Object> b) {
        jdbc.update("DELETE FROM usuario_rol WHERE id_usuario = ?", id);
        for (Object idRol : Binds.lista(b.get("rolesSeleccionados"))) {
            jdbc.update("INSERT INTO usuario_rol (id_usuario, id_rol) VALUES (?, ?)", id, idRol);
        }
    }

    public void actualizarAdmin(long id, Map<String, Object> b) {
        validarUnicos(b.get("dni"), b.get("correo"), id);
        String sql = """
                UPDATE usuarios
                SET dni = ?, nombres = ?, apellidos = ?, telefono = ?, direccion = ?, correo = ?
                WHERE id_usuario = ?
                """;
        int filas = jdbc.update(sql, b.get("dni"), b.get("nombres"), b.get("apellidos"),
                b.get("telefono"), b.get("direccion"), b.get("correo"), id);
        if (filas == 0) {
            throw new ApiException(404, "Usuario no encontrado");
        }
    }

    public void cambiarEstado(long id, Map<String, Object> b) {
        int filas = jdbc.update("UPDATE usuarios SET estado = ? WHERE id_usuario = ?", b.get("estado"), id);
        if (filas == 0) {
            throw new ApiException(404, "Usuario no encontrado");
        }
    }

    /** Mensajes separados: primero se revisa el DNI y luego el correo. */
    private void validarUnicos(Object dni, Object correo, Long idExcluido) {
        if (Unicidad.existe(jdbc, "usuarios", "id_usuario", "dni", dni, idExcluido, false)) {
            throw new ApiException(400, "El DNI ya está registrado");
        }
        if (Unicidad.existe(jdbc, "usuarios", "id_usuario", "correo", correo, idExcluido, true)) {
            throw new ApiException(400, "El correo ya está registrado");
        }
    }

    private static String texto(Object o) {
        return o == null ? null : o.toString();
    }
}
