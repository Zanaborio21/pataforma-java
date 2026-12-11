package com.pataforma.common;

import java.sql.PreparedStatement;
import java.util.Map;

import org.springframework.jdbc.core.ArgumentPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

public final class Sql {

    private Sql() {
    }

    /**
     * Ejecuta un INSERT y devuelve el id generado por Oracle (equivale al
     * "RETURNING id INTO :out" de node-oracledb). Devuelve null si el driver no lo informa.
     *
     * @param columnaId nombre de la columna identidad en MAYÚSCULAS (ej. "ID_LOTE")
     */
    public static Long insertarConId(JdbcTemplate jdbc, String sql, String columnaId, Object... args) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] { columnaId });
            new ArgumentPreparedStatementSetter(args).setValues(ps);
            return ps;
        }, keys);

        Map<String, Object> generadas = keys.getKeys();
        if (generadas != null) {
            for (Map.Entry<String, Object> e : generadas.entrySet()) {
                if (e.getKey().equalsIgnoreCase(columnaId) && e.getValue() instanceof Number n) {
                    return n.longValue();
                }
            }
        }
        return null;
    }
}
