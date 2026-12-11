package com.pataforma.service;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.pataforma.common.ApiException;
import com.pataforma.common.Rows;

@Service
public class CitaService {

    private static final int AFORO_MAXIMO_PELUQUERIA = 5;

    private final JdbcTemplate jdbc;

    public CitaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void crear(Map<String, Object> b) {
        Object inicio = b.get("fecha_hora_inicio");
        Object fin = b.get("fecha_hora_fin");

        String sqlDoctor = """
                SELECT COUNT(*) FROM citas
                WHERE id_usuario = ?
                  AND estado != 'Cancelada'
                  AND (fecha_hora_inicio < TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS')
                       AND fecha_hora_fin > TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS'))
                """;
        if (contar(sqlDoctor, b.get("id_usuario"), fin, inicio) > 0) {
            throw new ApiException(409, "El veterinario ya tiene una cita asignada en ese horario.");
        }

        String sqlConsultorio = """
                SELECT COUNT(*) FROM citas
                WHERE id_consultorio = ?
                  AND estado != 'Cancelada'
                  AND (fecha_hora_inicio < TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS')
                       AND fecha_hora_fin > TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS'))
                """;
        if (contar(sqlConsultorio, b.get("id_consultorio"), fin, inicio) > 0) {
            throw new ApiException(409, "El consultorio seleccionado se encuentra ocupado en ese horario.");
        }

        String sqlAforo = """
                SELECT COUNT(*)
                FROM citas c
                JOIN tipos_cita t ON c.id_tipo = t.id_tipo
                WHERE t.nombre LIKE '%Peluquería%'
                  AND c.estado != 'Cancelada'
                  AND (c.fecha_hora_inicio < TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS')
                       AND c.fecha_hora_fin > TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS'))
                """;
        if (contar(sqlAforo, fin, inicio) >= AFORO_MAXIMO_PELUQUERIA) {
            throw new ApiException(409, "Aforo máximo de peluquería (5 mascotas) alcanzado para este horario.");
        }

        String sqlInsert = """
                INSERT INTO citas (id_paciente, id_usuario, id_consultorio, id_tipo,
                                   fecha_hora_inicio, fecha_hora_fin, motivo, estado)
                VALUES (?, ?, ?, ?, TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS'),
                        TO_TIMESTAMP(?, 'YYYY-MM-DD HH24:MI:SS'), ?, 'Pendiente')
                """;
        jdbc.update(sqlInsert, b.get("id_paciente"), b.get("id_usuario"), b.get("id_consultorio"),
                b.get("id_tipo"), inicio, fin, b.get("motivo"));
    }

    public List<Map<String, Object>> listar() {
        String sql = """
                SELECT
                    c.id_cita,
                    c.id_paciente,
                    TO_CHAR(c.fecha_hora_inicio, 'YYYY-MM-DD"T"HH24:MI:SS') AS "start",
                    TO_CHAR(c.fecha_hora_fin, 'YYYY-MM-DD"T"HH24:MI:SS') AS "end",
                    c.motivo,
                    c.estado,
                    p.nombre AS paciente,
                    u.nombres || ' ' || u.apellidos AS veterinario,
                    con.nombre AS consultorio,
                    t.nombre AS tipo_cita,
                    t.color_calendario AS "color",
                    tu.nombres || ' ' || tu.apellidos AS tutor,
                    tu.telefono AS telefono_tutor
                FROM citas c
                JOIN pacientes p ON c.id_paciente = p.id_paciente
                LEFT JOIN tutores tu ON p.id_tutor = tu.id_tutor
                JOIN usuarios u ON c.id_usuario = u.id_usuario
                JOIN consultorios con ON c.id_consultorio = con.id_consultorio
                JOIN tipos_cita t ON c.id_tipo = t.id_tipo
                WHERE c.estado != 'Cancelada'
                """;
        return Rows.query(jdbc, sql);
    }

    public void actualizarEstado(long id, Map<String, Object> b) {
        int filas = jdbc.update("UPDATE citas SET estado = ? WHERE id_cita = ?", b.get("estado"), id);
        if (filas == 0) {
            throw new ApiException(404, "Cita no encontrada.");
        }
    }

    private long contar(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0L : n;
    }
}
