package com.pataforma.service;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.pataforma.common.ApiException;
import com.pataforma.common.Binds;
import com.pataforma.common.Rows;

@Service
public class PacienteService {

    private final JdbcTemplate jdbc;

    public PacienteService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listar() {
        String sql = """
                SELECT p.id_paciente, p.nombre as nombre_paciente, p.especie, p.raza,
                       p.fecha_nac, p.peso_kg, p.sexo,
                       t.nombres || ' ' || t.apellidos as nombre_tutor,
                       t.telefono as telefono_tutor
                FROM pacientes p
                LEFT JOIN tutores t ON p.id_tutor = t.id_tutor
                ORDER BY p.id_paciente DESC
                """;
        return Rows.query(jdbc, sql);
    }

    public int crear(Map<String, Object> b) {
        String sql = """
                INSERT INTO pacientes (id_tutor, nombre, especie, raza, fecha_nac, peso_kg, sexo)
                VALUES (?, ?, ?, ?, TO_DATE(?, 'YYYY-MM-DD'), ?, ?)
                """;
        return jdbc.update(sql, b.get("id_tutor"), b.get("nombre"), b.get("especie"), b.get("raza"),
                b.get("fecha_nac"), b.get("peso_kg"), b.get("sexo"));
    }

    public void actualizar(long id, Map<String, Object> b) {
        String sql = """
                UPDATE pacientes
                SET nombre = ?, especie = ?, raza = ?,
                    fecha_nac = ?, peso_kg = ?, sexo = ?
                WHERE id_paciente = ?
                """;
        int filas = jdbc.update(sql, b.get("nombre"), b.get("especie"), b.get("raza"),
                Binds.fecha(b.get("fecha_nac")), Binds.decimal(b.get("peso_kg")), b.get("sexo"), id);
        if (filas == 0) {
            throw new ApiException(404, "Paciente no encontrado");
        }
    }
}
