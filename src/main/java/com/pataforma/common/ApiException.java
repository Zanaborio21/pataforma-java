package com.pataforma.common;

/**
 * Error de negocio con código HTTP y cuerpo {"<clave>": "<mensaje>"}.
 * Por defecto la clave es "error", igual que en la API original.
 */
public class ApiException extends RuntimeException {

    private final int status;
    private final String key;

    public ApiException(int status, String message) {
        this(status, "error", message);
    }

    public ApiException(int status, String key, String message) {
        super(message);
        this.status = status;
        this.key = key;
    }

    public int getStatus() {
        return status;
    }

    public String getKey() {
        return key;
    }
}
