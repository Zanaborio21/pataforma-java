package com.pataforma.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.pataforma.common.Rows;

@Service
public class CatalogoService {

    private final JdbcTemplate jdbc;

    public CatalogoService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> roles() {
        return Rows.query(jdbc, "SELECT id_rol, nombre FROM roles");
    }

    public List<Map<String, Object>> consultorios() {
        return Rows.query(jdbc, "SELECT id_consultorio, nombre FROM consultorios");
    }

    public List<Map<String, Object>> tiposCita() {
        return Rows.query(jdbc,
                "SELECT id_tipo, nombre, duracion_minutos, color_calendario FROM tipos_cita");
    }

    public Map<String, Object> estadisticas() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalPacientes", contar("SELECT COUNT(*) FROM pacientes"));
        stats.put("totalTutores", contar("SELECT COUNT(*) FROM tutores"));
        stats.put("totalUsuarios", contar("SELECT COUNT(*) FROM usuarios"));
        return stats;
    }

    private long contar(String sql) {
        Long n = jdbc.queryForObject(sql, Long.class);
        return n == null ? 0L : n;
    }
}
