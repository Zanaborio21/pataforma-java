package com.pataforma.service;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.pataforma.common.ApiException;
import com.pataforma.common.OracleErrors;
import com.pataforma.common.Rows;

@Service
public class HistoriaService {

    private final JdbcTemplate jdbc;

    public HistoriaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void crear(Map<String, Object> b) {
        String sql = """
                INSERT INTO historias_clinicas
                (id_cita, temperatura, frecuencia_cardiaca, frecuencia_respiratoria, anamnesis, diagnostico)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try {
            jdbc.update(sql, b.get("id_cita"), b.get("temperatura"), b.get("frecuencia_cardiaca"),
                    b.get("frecuencia_respiratoria"), b.get("anamnesis"), b.get("diagnostico"));
        } catch (DataAccessException e) {
            if (OracleErrors.esUnico(e)) {
                throw new ApiException(400, "Esta cita ya tiene una historia clínica registrada.");
            }
            throw e;
        }
    }

    public Map<String, Object> obtenerPorCita(long idCita) {
        List<Map<String, Object>> filas =
                Rows.query(jdbc, "SELECT * FROM historias_clinicas WHERE id_cita = ?", idCita);
        if (filas.isEmpty()) {
            throw new ApiException(404, "mensaje", "No hay historia clínica registrada para esta cita.");
        }
        return filas.get(0);
    }

    public List<Map<String, Object>> obtenerPorPaciente(long idPaciente) {
        String sql = """
                SELECT
                    h.id_historia,
                    h.temperatura,
                    h.frecuencia_cardiaca,
                    h.frecuencia_respiratoria,
                    h.anamnesis,
                    h.diagnostico,
                    TO_CHAR(h.fecha_registro, 'DD/MM/YYYY') AS fecha_registro,
                    TO_CHAR(c.fecha_hora_inicio, 'DD/MM/YYYY') AS fecha_cita,
                    c.motivo,
                    u.nombres || ' ' || u.apellidos AS veterinario
                FROM historias_clinicas h
                JOIN citas c ON h.id_cita = c.id_cita
                JOIN usuarios u ON c.id_usuario = u.id_usuario
                WHERE c.id_paciente = ?
                ORDER BY c.fecha_hora_inicio DESC
                """;
        return Rows.query(jdbc, sql, idPaciente);
    }
}
