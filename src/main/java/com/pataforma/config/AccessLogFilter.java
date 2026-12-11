package com.pataforma.config;

import java.io.IOException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Registro de cada petición en formato "combined" (equivale a morgan('combined') en Node).
 * Se omiten las peticiones OPTIONS. Sale por el logger "ACCESS" hacia consola y logs/combined.log.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AccessLogFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("ACCESS");
    private static final DateTimeFormatter CLF =
            DateTimeFormatter.ofPattern("dd/MMM/yyyy:HH:mm:ss Z", Locale.ENGLISH);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            log.info(linea(request, response));
        }
    }

    private String linea(HttpServletRequest request, HttpServletResponse response) {
        String query = request.getQueryString();
        String url = request.getRequestURI() + (query == null ? "" : "?" + query);
        String longitud = response.getHeader("Content-Length");
        return String.format("%s - - [%s] \"%s %s %s\" %d %s \"%s\" \"%s\"",
                request.getRemoteAddr(),
                ZonedDateTime.now().format(CLF),
                request.getMethod(),
                url,
                request.getProtocol(),
                response.getStatus(),
                longitud == null ? "-" : longitud,
                valor(request.getHeader("Referer")),
                valor(request.getHeader("User-Agent")));
    }

    private static String valor(String s) {
        return (s == null || s.isEmpty()) ? "-" : s;
    }
}
