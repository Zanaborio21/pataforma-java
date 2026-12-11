package com.pataforma.common;

import java.sql.SQLException;

import org.springframework.dao.DuplicateKeyException;

public final class OracleErrors {

    private OracleErrors() {
    }

    /** true si la causa es ORA-00001 (violación de restricción UNIQUE). */
    public static boolean esUnico(Throwable t) {
        while (t != null) {
            if (t instanceof DuplicateKeyException) {
                return true;
            }
            if (t instanceof SQLException se && se.getErrorCode() == 1) {
                return true;
            }
            String m = t.getMessage();
            if (m != null && m.contains("ORA-00001")) {
                return true;
            }
            t = (t.getCause() == t) ? null : t.getCause();
        }
        return false;
    }
}
