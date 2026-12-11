package com.pataforma.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.pataforma.common.ApiException;
import com.pataforma.common.Binds;
import com.pataforma.common.Guard;
import com.pataforma.service.UsuarioService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @GetMapping
    public List<Map<String, Object>> listar() {
        return Guard.run("Error interno al consultar la base de datos", service::listar);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> crear(@RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al registrar el usuario", () -> service.crear(Binds.orEmpty(body)));
        return Map.of("mensaje", "Usuario y roles registrados exitosamente");
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody(required = false) Map<String, Object> body) {
        return Guard.run("Error interno del servidor", () -> service.login(Binds.orEmpty(body)));
    }

    @PutMapping({ "/perfil", "/perfil/" })
    public Map<String, String> actualizarPerfil(@RequestBody(required = false) Map<String, Object> body,
                                                HttpServletRequest request) {
        Map<String, Object> b = Binds.orEmpty(body);
        DecodedJWT jwt = (DecodedJWT) request.getAttribute("usuario");
        Long idToken = (jwt == null) ? null : jwt.getClaim("id").asLong();
        Object idBody = b.get("id_usuario");
        if (idToken == null || idBody == null || !idToken.toString().equals(idBody.toString())) {
            throw new ApiException(403, "Solo puede modificar su propio perfil");
        }
        Guard.runVoid("Error interno al actualizar datos", () -> service.actualizarPerfil(b));
        return Map.of("mensaje", "Datos actualizados exitosamente");
    }

    @PutMapping("/{id}/roles")
    public Map<String, String> actualizarRoles(@PathVariable long id,
                                               @RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al actualizar roles", () -> service.actualizarRoles(id, Binds.orEmpty(body)));
        return Map.of("mensaje", "Roles actualizados exitosamente");
    }

    @PutMapping("/{id}")
    public Map<String, String> actualizarAdmin(@PathVariable long id,
                                               @RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al actualizar datos", () -> service.actualizarAdmin(id, Binds.orEmpty(body)));
        return Map.of("mensaje", "Datos actualizados exitosamente");
    }

    @PutMapping("/{id}/estado")
    public Map<String, String> cambiarEstado(@PathVariable long id,
                                             @RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al actualizar estado", () -> service.cambiarEstado(id, Binds.orEmpty(body)));
        return Map.of("mensaje", "Estado del usuario actualizado");
    }
}
