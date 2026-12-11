package com.pataforma.service;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.pataforma.common.ApiException;
import com.pataforma.common.OracleErrors;
import com.pataforma.common.Rows;
import com.pataforma.common.Unicidad;

@Service
public class TutorService {

    private final JdbcTemplate jdbc;

    public TutorService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listar() {
        return Rows.query(jdbc, "SELECT * FROM tutores ORDER BY id_tutor DESC");
    }

    public int crear(Map<String, Object> b) {
        validarUnicos(b.get("dni"), b.get("correo"), null);
        String sql = """
                INSERT INTO tutores (dni, nombres, apellidos, telefono, correo, direccion)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try {
            return jdbc.update(sql, b.get("dni"), b.get("nombres"), b.get("apellidos"),
                    b.get("telefono"), b.get("correo"), b.get("direccion"));
        } catch (DataAccessException e) {
            if (OracleErrors.esUnico(e)) {
                throw new ApiException(400, "El DNI o el correo ya está registrado");
            }
            throw e;
        }
    }

    public void actualizar(long id, Map<String, Object> b) {
        validarUnicos(b.get("dni"), b.get("correo"), id);
        String sql = """
                UPDATE tutores
                SET dni = ?, nombres = ?, apellidos = ?, telefono = ?, correo = ?, direccion = ?
                WHERE id_tutor = ?
                """;
        int filas = jdbc.update(sql, b.get("dni"), b.get("nombres"), b.get("apellidos"),
                b.get("telefono"), b.get("correo"), b.get("direccion"), id);
        if (filas == 0) {
            throw new ApiException(404, "Tutor no encontrado");
        }
    }

    //2 pasos
    private void validarUnicos(Object dni, Object correo, Long idExcluido) {
        if (Unicidad.existe(jdbc, "tutores", "id_tutor", "dni", dni, idExcluido, false)) {
            throw new ApiException(400, "El DNI ya está registrado");
        }
        if (Unicidad.existe(jdbc, "tutores", "id_tutor", "correo", correo, idExcluido, true)) {
            throw new ApiException(400, "El correo ya está registrado");
        }
    }
}
