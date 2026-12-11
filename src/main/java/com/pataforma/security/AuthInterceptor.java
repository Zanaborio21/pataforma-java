package com.pataforma.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final String rolAdmin;

    public AuthInterceptor(JwtService jwtService,
                           @Value("${pataforma.security.admin-role:Administrador}") String rolAdmin) {
        this.jwtService = jwtService;
        this.rolAdmin = rolAdmin;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        // cors pal token
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }

        String header = request.getHeader("Authorization");
        String token = null;
        if (header != null) {
            String[] partes = header.split(" ");
            if (partes.length > 1) {
                token = partes[1];
            }
        }

        if (token == null || token.isEmpty()) {
            escribir(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "{\"error\":\"Acceso denegado: Token no proporcionado\"}");
            return false;
        }

        DecodedJWT jwt;
        try {
            jwt = jwtService.verificar(token);
        } catch (JWTVerificationException e) {
            escribir(response, HttpServletResponse.SC_FORBIDDEN,
                    "{\"error\":\"Token inválido o expirado\"}");
            return false;
        }

        if (requiereAdmin(request) && !tieneRol(jwt, rolAdmin)) {
            escribir(response, HttpServletResponse.SC_FORBIDDEN,
                    "{\"error\":\"No tiene permisos para realizar esta acción\"}");
            return false;
        }

        request.setAttribute("usuario", jwt);
        return true;
    }

    private boolean requiereAdmin(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        boolean esUsuarios = path.equals("/api/usuarios") || path.startsWith("/api/usuarios/");
        if (!esUsuarios) {
            return false;
        }
        if ("GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        return !path.equals("/api/usuarios/perfil");
    }

    private boolean tieneRol(DecodedJWT jwt, String rol) {
        String roles = jwt.getClaim("roles").asString();
        if (roles == null) {
            return false;
        }
        for (String r : roles.split(",")) {
            if (r.trim().equalsIgnoreCase(rol)) {
                return true;
            }
        }
        return false;
    }

    private void escribir(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(json);
    }
}
