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

import com.pataforma.common.Binds;
import com.pataforma.common.Guard;
import com.pataforma.service.CitaService;

@RestController
@RequestMapping("/api/citas")
public class CitaController {

    private final CitaService service;

    public CitaController(CitaService service) {
        this.service = service;
    }

    @GetMapping
    public List<Map<String, Object>> listar() {
        return Guard.run("Error interno al consultar la agenda médica.", service::listar);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> crear(@RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al registrar la cita.", () -> service.crear(Binds.orEmpty(body)));
        return Map.of("mensaje", "Cita médica agendada exitosamente.");
    }

    @PutMapping("/{id}/estado")
    public Map<String, String> actualizarEstado(@PathVariable long id,
                                                @RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al actualizar la cita.",
                () -> service.actualizarEstado(id, Binds.orEmpty(body)));
        return Map.of("mensaje", "Estado actualizado correctamente.");
    }
}
