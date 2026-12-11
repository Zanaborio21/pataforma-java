package com.pataforma.common;

import java.math.BigDecimal;
import java.sql.Clob;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

/**
 * Convierte filas de Oracle a Map para serializarlas a JSON igual que lo hacía
 * node-oracledb con OUT_FORMAT_OBJECT:
 *  - las claves son los nombres de columna tal como los devuelve Oracle
 *    (MAYÚSCULAS, salvo alias entre comillas como "start", "end", "color");
 *  - NUMBER pasa a número JSON (entero si no tiene decimales);
 *  - DATE/TIMESTAMP pasan a texto ISO 8601 (yyyy-MM-ddTHH:mm:ss.SSSZ).
 */
public final class Rows {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
    private static final RowMapper<Map<String, Object>> MAPPER = Rows::mapRow;

    private Rows() {
    }

    public static List<Map<String, Object>> query(JdbcTemplate jdbc, String sql, Object... args) {
        return jdbc.query(sql, MAPPER, args);
    }

    private static Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
        ResultSetMetaData md = rs.getMetaData();
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 1; i <= md.getColumnCount(); i++) {
            row.put(md.getColumnLabel(i), valor(rs, md.getColumnType(i), i));
        }
        return row;
    }

    private static Object valor(ResultSet rs, int type, int i) throws SQLException {
        if (type == Types.DATE || type == Types.TIMESTAMP) {
            Timestamp ts = rs.getTimestamp(i);
            return ts == null ? null : ts.toLocalDateTime().format(ISO);
        }
        return normalizar(rs.getObject(i));
    }

    private static Object normalizar(Object o) throws SQLException {
        if (o == null) {
            return null;
        }
        if (o instanceof BigDecimal bd) {
            return numero(bd);
        }
        if (o instanceof Clob c) {
            return c.getSubString(1, (int) c.length());
        }
        if (o instanceof Timestamp ts) {
            return ts.toLocalDateTime().format(ISO);
        }
        if (o instanceof java.sql.Date d) {
            return d.toLocalDate().atStartOfDay().format(ISO);
        }
        if (o instanceof OffsetDateTime odt) {
            return odt.withOffsetSameInstant(ZoneOffset.UTC).format(ISO);
        }
        return o;
    }

    /** Número JSON como lo daba node-oracledb: entero si no tiene decimales. */
    public static Number numero(BigDecimal bd) {
        if (bd.stripTrailingZeros().scale() <= 0) {
            try {
                return bd.longValueExact();
            } catch (ArithmeticException e) {
                return bd;
            }
        }
        return bd.doubleValue();
    }
}
