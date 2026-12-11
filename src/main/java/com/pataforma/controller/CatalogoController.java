package com.pataforma.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pataforma.common.Guard;
import com.pataforma.service.CatalogoService;

@RestController
@RequestMapping("/api")
public class CatalogoController {

    private final CatalogoService service;

    public CatalogoController(CatalogoService service) {
        this.service = service;
    }

    @GetMapping("/roles")
    public List<Map<String, Object>> roles() {
        return Guard.run("Error interno del servidor al consultar la base de datos", service::roles);
    }

    @GetMapping("/consultorios")
    public List<Map<String, Object>> consultorios() {
        return Guard.run("Error al consultar los consultorios.", service::consultorios);
    }

    @GetMapping("/tipos-cita")
    public List<Map<String, Object>> tiposCita() {
        return Guard.run("Error al consultar los tipos de cita.", service::tiposCita);
    }

    @GetMapping("/dashboard/stats")
    public Map<String, Object> estadisticas() {
        return Guard.run("Error al consultar estadísticas", service::estadisticas);
    }
}
