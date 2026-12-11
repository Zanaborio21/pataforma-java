package com.pataforma.common;

import org.springframework.jdbc.core.JdbcTemplate;

/** Comprobación previa de unicidad para dar mensajes claros por campo (DNI / correo). */
public final class Unicidad {

    private Unicidad() {
    }

    /**
     * @param tabla, columnaId, columna  nombres internos (nunca vienen del usuario)
     * @param idExcluido                 id del propio registro al editar (null al crear)
     */
    public static boolean existe(JdbcTemplate jdbc, String tabla, String columnaId, String columna,
                                 Object valor, Long idExcluido, boolean ignorarMayusculas) {
        if (valor == null || valor.toString().isBlank()) {
            return false;
        }
        String cmp = ignorarMayusculas ? "LOWER(" + columna + ") = LOWER(?)" : columna + " = ?";
        String sql = "SELECT COUNT(*) FROM " + tabla + " WHERE " + cmp;
        Long n;
        if (idExcluido != null) {
            n = jdbc.queryForObject(sql + " AND " + columnaId + " <> ?", Long.class, valor, idExcluido);
        } else {
            n = jdbc.queryForObject(sql, Long.class, valor);
        }
        return n != null && n > 0;
    }

    public static Long aLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number n) {
            return n.longValue();
        }
        return Long.valueOf(o.toString().trim());
    }
}
