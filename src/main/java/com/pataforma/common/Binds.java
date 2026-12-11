package com.pataforma.common;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Conversiones de valores que llegan en el JSON hacia tipos aptos para JDBC. */
public final class Binds {

    private Binds() {
    }

    public static Map<String, Object> orEmpty(Map<String, Object> body) {
        return body == null ? Collections.emptyMap() : body;
    }

    /** Equivale a "valor ? parseFloat(valor) : null" del original. */
    public static BigDecimal decimal(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        String s = o.toString().trim();
        return s.isEmpty() ? null : new BigDecimal(s);
    }

    /**
     * Acepta "YYYY-MM-DD" o un ISO completo ("2020-01-05T05:00:00.000Z"):
     * se toma solo la parte de fecha, sin conversiones de zona horaria.
     */
    public static Date fecha(Object o) {
        if (o == null) {
            return null;
        }
        String s = o.toString().trim();
        if (s.length() < 10) {
            return null;
        }
        return Date.valueOf(LocalDate.parse(s.substring(0, 10)));
    }

    public static List<?> lista(Object o) {
        return (o instanceof List<?> l) ? l : Collections.emptyList();
    }

    /** Equivale a Number(valor) de JavaScript: vacío -> 0; texto no numérico -> error. */
    public static BigDecimal numero(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        String s = o.toString().trim();
        return s.isEmpty() ? BigDecimal.ZERO : new BigDecimal(s);
    }

    /** "Falsy" de JavaScript: null, texto vacío, 0 o false. */
    public static boolean falsy(Object o) {
        if (o == null) {
            return true;
        }
        if (o instanceof Boolean b) {
            return !b;
        }
        if (o instanceof Number n) {
            return n.doubleValue() == 0;
        }
        return o.toString().isEmpty();
    }
}
