package com.pataforma.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pataforma.common.ApiException;
import com.pataforma.common.Binds;
import com.pataforma.common.OracleErrors;
import com.pataforma.common.Rows;
import com.pataforma.common.Sql;
import com.pataforma.common.Unicidad;

@Service
public class LiquidacionService {

    private record CitaInfo(long idTutor, String tipoCita, BigDecimal precioBase) {
    }

    private record ItemInsumo(String concepto, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal subtotal) {
    }

    private final JdbcTemplate jdbc;

    public LiquidacionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> citasPendientes() {
        String sql = """
                SELECT
                    c.id_cita,
                    TO_CHAR(c.fecha_hora_inicio, 'DD/MM/YYYY HH24:MI') AS fecha_cita,
                    c.estado,
                    p.nombre AS paciente,
                    t.id_tutor,
                    t.nombres || ' ' || t.apellidos AS tutor,
                    tc.nombre AS tipo_cita,
                    tc.precio_base AS costo_consulta,
                    NVL((
                        SELECT SUM(m.cantidad * i.precio_unitario)
                        FROM movimientos_inventario m
                        JOIN insumos_clinicos i ON m.id_insumo = i.id_insumo
                        WHERE m.id_cita = c.id_cita AND m.tipo_movimiento = 'SALIDA'
                    ), 0) AS total_insumos
                FROM citas c
                JOIN pacientes p ON c.id_paciente = p.id_paciente
                JOIN tutores t ON p.id_tutor = t.id_tutor
                JOIN tipos_cita tc ON c.id_tipo = tc.id_tipo
                LEFT JOIN liquidaciones l ON c.id_cita = l.id_cita
                WHERE l.id_liquidacion IS NULL
                  AND c.estado IN ('Pendiente', 'En Curso', 'Finalizada')
                ORDER BY c.fecha_hora_inicio DESC
                """;
        return Rows.query(jdbc, sql);
    }

    @Transactional
    public Map<String, Object> generar(Map<String, Object> b) {
        if (Binds.falsy(b.get("id_cita"))) {
            throw new ApiException(400, "La cita es requerida.");
        }
        Long idCita = Unicidad.aLong(b.get("id_cita"));

        String sqlCita = """
                SELECT p.id_tutor, tc.nombre AS tipo_cita, tc.precio_base
                FROM citas c
                JOIN pacientes p ON c.id_paciente = p.id_paciente
                JOIN tipos_cita tc ON c.id_tipo = tc.id_tipo
                WHERE c.id_cita = ?
                """;
        List<CitaInfo> citas = jdbc.query(sqlCita,
                (rs, i) -> new CitaInfo(rs.getLong("id_tutor"), rs.getString("tipo_cita"),
                        rs.getBigDecimal("precio_base")),
                idCita);
        if (citas.isEmpty()) {
            throw new ApiException(404, "Cita no encontrada.");
        }
        CitaInfo cita = citas.get(0);
        BigDecimal costoConsulta = cita.precioBase() == null ? BigDecimal.ZERO : cita.precioBase();

        String sqlInsumos = """
                SELECT
                    i.nombre AS concepto,
                    SUM(m.cantidad) AS cantidad,
                    i.precio_unitario,
                    SUM(m.cantidad * i.precio_unitario) AS subtotal
                FROM movimientos_inventario m
                JOIN insumos_clinicos i ON m.id_insumo = i.id_insumo
                WHERE m.id_cita = ? AND m.tipo_movimiento = 'SALIDA'
                GROUP BY i.nombre, i.precio_unitario
                """;
        List<ItemInsumo> insumos = jdbc.query(sqlInsumos,
                (rs, i) -> new ItemInsumo(rs.getString("concepto"), rs.getBigDecimal("cantidad"),
                        rs.getBigDecimal("precio_unitario"), rs.getBigDecimal("subtotal")),
                idCita);

        BigDecimal totalInsumos = BigDecimal.ZERO;
        for (ItemInsumo item : insumos) {
            totalInsumos = totalInsumos.add(item.subtotal());
        }
        BigDecimal totalGeneral = costoConsulta.add(totalInsumos);
        String metodoPago = Binds.falsy(b.get("metodo_pago")) ? "Efectivo" : b.get("metodo_pago").toString();

        String sqlLiq = """
                INSERT INTO liquidaciones (id_cita, id_tutor, costo_consulta, total_insumos, total_general, metodo_pago, estado)
                VALUES (?, ?, ?, ?, ?, ?, 'Cerrada')
                """;
        Long idLiquidacion;
        try {
            idLiquidacion = Sql.insertarConId(jdbc, sqlLiq, "ID_LIQUIDACION",
                    idCita, cita.idTutor(), costoConsulta, totalInsumos, totalGeneral, metodoPago);
        } catch (DataAccessException e) {
            if (OracleErrors.esUnico(e)) {
                throw new ApiException(400, "Esta cita ya cuenta con una liquidación emitida.");
            }
            throw e;
        }
        if (idLiquidacion == null) {
            idLiquidacion = jdbc.queryForObject("SELECT id_liquidacion FROM liquidaciones WHERE id_cita = ?",
                    Long.class, idCita);
        }

        jdbc.update("""
                INSERT INTO detalle_liquidacion (id_liquidacion, concepto, tipo_item, cantidad, precio_unitario, subtotal)
                VALUES (?, ?, 'SERVICIO', 1, ?, ?)
                """, idLiquidacion, "Atención: " + cita.tipoCita(), costoConsulta, costoConsulta);

        for (ItemInsumo item : insumos) {
            jdbc.update("""
                    INSERT INTO detalle_liquidacion (id_liquidacion, concepto, tipo_item, cantidad, precio_unitario, subtotal)
                    VALUES (?, ?, 'INSUMO', ?, ?, ?)
                    """, idLiquidacion, item.concepto(), item.cantidad(), item.precioUnitario(), item.subtotal());
        }

        jdbc.update("UPDATE citas SET estado = 'Finalizada' WHERE id_cita = ?", idCita);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("mensaje", "Liquidación interna generada correctamente.");
        respuesta.put("id_liquidacion", idLiquidacion);
        respuesta.put("total_general", Rows.numero(totalGeneral));
        return respuesta;
    }

    public List<Map<String, Object>> listar(String desde, String hasta) {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    l.id_liquidacion,
                    l.id_cita,
                    TO_CHAR(l.fecha_emision, 'DD/MM/YYYY HH24:MI') AS fecha_emision,
                    t.nombres || ' ' || t.apellidos AS tutor,
                    t.dni,
                    p.nombre AS paciente,
                    l.costo_consulta,
                    l.total_insumos,
                    l.total_general,
                    l.metodo_pago,
                    l.estado
                FROM liquidaciones l
                JOIN citas c ON l.id_cita = c.id_cita
                JOIN pacientes p ON c.id_paciente = p.id_paciente
                JOIN tutores t ON l.id_tutor = t.id_tutor
                WHERE 1 = 1
                """);
        List<Object> binds = new ArrayList<>();
        if (desde != null && !desde.isEmpty()) {
            binds.add(desde);
            sql.append(" AND TRUNC(l.fecha_emision) >= TO_DATE(?, 'YYYY-MM-DD')");
        }
        if (hasta != null && !hasta.isEmpty()) {
            binds.add(hasta);
            sql.append(" AND TRUNC(l.fecha_emision) <= TO_DATE(?, 'YYYY-MM-DD')");
        }
        sql.append(" ORDER BY l.fecha_emision DESC");
        return Rows.query(jdbc, sql.toString(), binds.toArray());
    }

    public Map<String, Object> detalle(long id) {
        String sqlCab = """
                SELECT
                    l.id_liquidacion,
                    l.id_cita,
                    TO_CHAR(l.fecha_emision, 'DD/MM/YYYY HH24:MI') AS fecha_emision,
                    t.nombres || ' ' || t.apellidos AS tutor,
                    t.dni,
                    p.nombre AS paciente,
                    l.costo_consulta,
                    l.total_insumos,
                    l.total_general,
                    l.metodo_pago,
                    l.estado
                FROM liquidaciones l
                JOIN citas c ON l.id_cita = c.id_cita
                JOIN pacientes p ON c.id_paciente = p.id_paciente
                JOIN tutores t ON l.id_tutor = t.id_tutor
                WHERE l.id_liquidacion = ?
                """;
        String sqlDet = """
                SELECT id_detalle, concepto, tipo_item, cantidad, precio_unitario, subtotal
                FROM detalle_liquidacion
                WHERE id_liquidacion = ?
                ORDER BY id_detalle ASC
                """;
        List<Map<String, Object>> cabecera = Rows.query(jdbc, sqlCab, id);
        if (cabecera.isEmpty()) {
            throw new ApiException(404, "Liquidación no encontrada.");
        }
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("cabecera", cabecera.get(0));
        respuesta.put("items", Rows.query(jdbc, sqlDet, id));
        return respuesta;
    }
}
