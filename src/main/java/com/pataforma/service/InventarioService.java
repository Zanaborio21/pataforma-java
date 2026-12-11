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
public class InventarioService {

    public record Lote(long idLote, String codigo, BigDecimal disponible) {
    }

    public record Descuento(Lote lote, BigDecimal cantidad) {
    }

    private final JdbcTemplate jdbc;

    public InventarioService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listarInsumos() {
        String sql = """
                SELECT
                    i.id_insumo,
                    i.nombre,
                    i.categoria,
                    i.unidad_medida,
                    i.precio_unitario,
                    i.stock_minimo,
                    NVL(SUM(CASE WHEN l.fecha_vencimiento >= TRUNC(SYSDATE) THEN l.cantidad_disponible ELSE 0 END), 0) AS stock_disponible,
                    TO_CHAR(MIN(CASE WHEN l.cantidad_disponible > 0 AND l.fecha_vencimiento >= TRUNC(SYSDATE) THEN l.fecha_vencimiento END), 'YYYY-MM-DD') AS proximo_vencimiento
                FROM insumos_clinicos i
                LEFT JOIN lotes_inventario l ON i.id_insumo = l.id_insumo
                WHERE i.estado = 1
                GROUP BY i.id_insumo, i.nombre, i.categoria, i.unidad_medida, i.precio_unitario, i.stock_minimo
                ORDER BY i.nombre ASC
                """;
        return Rows.query(jdbc, sql);
    }

    public void crearInsumo(Map<String, Object> b) {
        String sql = """
                INSERT INTO insumos_clinicos (nombre, categoria, unidad_medida, precio_unitario, stock_minimo)
                VALUES (?, ?, ?, ?, ?)
                """;
        BigDecimal stockMinimo = Binds.falsy(b.get("stock_minimo"))
                ? BigDecimal.valueOf(5)
                : Binds.numero(b.get("stock_minimo"));
        try {
            jdbc.update(sql, b.get("nombre"), b.get("categoria"), b.get("unidad_medida"),
                    Binds.numero(b.get("precio_unitario")), stockMinimo);
        } catch (DataAccessException e) {
            if (OracleErrors.esUnico(e)) {
                throw new ApiException(400, "Ya existe un insumo con ese nombre.");
            }
            throw e;
        }
    }

    public List<Map<String, Object>> listarLotes() {
        String sql = """
                SELECT
                    l.id_lote,
                    l.id_insumo,
                    i.nombre AS insumo,
                    i.unidad_medida,
                    l.codigo_lote,
                    l.cantidad_inicial,
                    l.cantidad_disponible,
                    TO_CHAR(l.fecha_ingreso, 'DD/MM/YYYY') AS fecha_ingreso,
                    TO_CHAR(l.fecha_vencimiento, 'YYYY-MM-DD') AS fecha_vencimiento,
                    TRUNC(l.fecha_vencimiento) - TRUNC(SYSDATE) AS dias_restantes,
                    CASE
                        WHEN TRUNC(l.fecha_vencimiento) < TRUNC(SYSDATE) THEN 'Vencido'
                        WHEN TRUNC(l.fecha_vencimiento) - TRUNC(SYSDATE) <= 30 THEN 'Por vencer'
                        ELSE 'Vigente'
                    END AS estado_lote
                FROM lotes_inventario l
                JOIN insumos_clinicos i ON l.id_insumo = i.id_insumo
                ORDER BY l.fecha_vencimiento ASC, l.id_lote ASC
                """;
        return Rows.query(jdbc, sql);
    }

    @Transactional
    public long registrarLote(Map<String, Object> b) {
        Long idInsumo = Unicidad.aLong(b.get("id_insumo"));
        Object codigo = b.get("codigo_lote");
        BigDecimal cantidad = Binds.numero(b.get("cantidad_inicial"));

        String sqlLote = """
                INSERT INTO lotes_inventario (id_insumo, codigo_lote, cantidad_inicial, cantidad_disponible, fecha_vencimiento)
                VALUES (?, ?, ?, ?, TO_DATE(?, 'YYYY-MM-DD'))
                """;
        Long idLote;
        try {
            idLote = Sql.insertarConId(jdbc, sqlLote, "ID_LOTE",
                    idInsumo, codigo, cantidad, cantidad, b.get("fecha_vencimiento"));
        } catch (DataAccessException e) {
            if (OracleErrors.esUnico(e)) {
                throw new ApiException(400, "El código de lote ya existe.");
            }
            throw e;
        }
        if (idLote == null) {
            idLote = jdbc.queryForObject("SELECT id_lote FROM lotes_inventario WHERE codigo_lote = ?",
                    Long.class, codigo);
        }

        jdbc.update("""
                INSERT INTO movimientos_inventario (id_lote, id_insumo, tipo_movimiento, cantidad, observacion)
                VALUES (?, ?, 'ENTRADA', ?, ?)
                """, idLote, idInsumo, cantidad, "Ingreso de lote " + codigo);
        return idLote;
    }


    @Transactional
    public Map<String, Object> descontarFifo(Map<String, Object> b) {
        BigDecimal cantidad = cantidadValida(b.get("cantidad"));
        if (Binds.falsy(b.get("id_insumo")) || cantidad == null || cantidad.signum() <= 0) {
            throw new ApiException(400, "Insumo y cantidad válida son requeridos.");
        }
        Long idInsumo = Unicidad.aLong(b.get("id_insumo"));

        String sqlLotes = """
                SELECT id_lote, codigo_lote, cantidad_disponible
                FROM lotes_inventario
                WHERE id_insumo = ?
                  AND cantidad_disponible > 0
                  AND TRUNC(fecha_vencimiento) >= TRUNC(SYSDATE)
                ORDER BY fecha_vencimiento ASC, id_lote ASC
                FOR UPDATE
                """;
        List<Lote> lotes = jdbc.query(sqlLotes,
                (rs, i) -> new Lote(rs.getLong("id_lote"), rs.getString("codigo_lote"),
                        rs.getBigDecimal("cantidad_disponible")),
                idInsumo);

        BigDecimal stockTotal = BigDecimal.ZERO;
        for (Lote l : lotes) {
            stockTotal = stockTotal.add(l.disponible());
        }
        if (stockTotal.compareTo(cantidad) < 0) {
            throw new ApiException(400, "Stock vigente insuficiente. Disponible: " + Rows.numero(stockTotal));
        }

        Long idCita = Binds.falsy(b.get("id_cita")) ? null : Unicidad.aLong(b.get("id_cita"));
        String observacion = Binds.falsy(b.get("observacion"))
                ? "Descuento automático FIFO"
                : b.get("observacion").toString();

        List<Map<String, Object>> lotesAfectados = new ArrayList<>();
        for (Descuento d : distribuir(lotes, cantidad)) {
            jdbc.update("UPDATE lotes_inventario SET cantidad_disponible = cantidad_disponible - ? WHERE id_lote = ?",
                    d.cantidad(), d.lote().idLote());
            jdbc.update("""
                    INSERT INTO movimientos_inventario (id_lote, id_insumo, id_cita, tipo_movimiento, cantidad, observacion)
                    VALUES (?, ?, ?, 'SALIDA', ?, ?)
                    """, d.lote().idLote(), idInsumo, idCita, d.cantidad(), observacion);

            Map<String, Object> afectado = new LinkedHashMap<>();
            afectado.put("codigo_lote", d.lote().codigo());
            afectado.put("cantidad_descontada", Rows.numero(d.cantidad()));
            lotesAfectados.add(afectado);
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("mensaje", "Descuento FIFO ejecutado correctamente.");
        respuesta.put("lotes_afectados", lotesAfectados);
        return respuesta;
    }


    public static List<Descuento> distribuir(List<Lote> lotes, BigDecimal cantidad) {
        List<Descuento> plan = new ArrayList<>();
        BigDecimal restante = cantidad;
        for (Lote lote : lotes) {
            if (restante.signum() <= 0) {
                break;
            }
            BigDecimal descontar = lote.disponible().min(restante);
            plan.add(new Descuento(lote, descontar));
            restante = restante.subtract(descontar);
        }
        return plan;
    }

    //falta verficar la consulta 
    public Map<String, Object> listarAlertas() {
        String sqlCaducidad = """
                SELECT
                    l.id_lote,
                    i.nombre AS insumo,
                    l.codigo_lote,
                    l.cantidad_disponible,
                    TO_CHAR(l.fecha_vencimiento, 'DD/MM/YYYY') AS fecha_vencimiento,
                    TRUNC(l.fecha_vencimiento) - TRUNC(SYSDATE) AS dias_restantes
                FROM lotes_inventario l
                JOIN insumos_clinicos i ON l.id_insumo = i.id_insumo
                WHERE l.cantidad_disponible > 0
                  AND TRUNC(l.fecha_vencimiento) <= TRUNC(SYSDATE) + 30
                ORDER BY l.fecha_vencimiento ASC
                """;
        String sqlStock = """
                SELECT
                    i.id_insumo,
                    i.nombre AS insumo,
                    i.stock_minimo,
                    NVL(SUM(CASE WHEN l.fecha_vencimiento >= TRUNC(SYSDATE) THEN l.cantidad_disponible ELSE 0 END), 0) AS stock_disponible
                FROM insumos_clinicos i
                LEFT JOIN lotes_inventario l ON i.id_insumo = l.id_insumo
                WHERE i.estado = 1
                GROUP BY i.id_insumo, i.nombre, i.stock_minimo
                HAVING NVL(SUM(CASE WHEN l.fecha_vencimiento >= TRUNC(SYSDATE) THEN l.cantidad_disponible ELSE 0 END), 0) <= i.stock_minimo
                """;
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("lotes_por_vencer", Rows.query(jdbc, sqlCaducidad));
        respuesta.put("stock_critico", Rows.query(jdbc, sqlStock));
        return respuesta;
    }

    private static BigDecimal cantidadValida(Object o) {
        try {
            return Binds.numero(o);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
