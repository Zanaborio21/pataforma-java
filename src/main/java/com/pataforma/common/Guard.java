package com.pataforma.common;

import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Equivale al try/catch de cada controlador de Node: los errores de negocio
 * (ApiException) pasan tal cual; cualquier otro error se registra en el log y
 * se responde 500 con el mensaje específico del endpoint.
 */
public final class Guard {

    private static final Logger log = LoggerFactory.getLogger(Guard.class);

    private Guard() {
    }

    public static <T> T run(String mensajeError500, Supplier<T> accion) {
        try {
            return accion.get();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.error(mensajeError500, e);
            throw new ApiException(500, mensajeError500);
        }
    }

    public static void runVoid(String mensajeError500, Runnable accion) {
        try {
            accion.run();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.error(mensajeError500, e);
            throw new ApiException(500, mensajeError500);
        }
    }
}
