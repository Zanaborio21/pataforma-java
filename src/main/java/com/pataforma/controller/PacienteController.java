package com.pataforma.controller;

import java.util.LinkedHashMap;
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
import com.pataforma.service.PacienteService;

@RestController
@RequestMapping("/api/pacientes")
public class PacienteController {

    private final PacienteService service;

    public PacienteController(PacienteService service) {
        this.service = service;
    }

    @GetMapping
    public List<Map<String, Object>> listar() {
        return Guard.run("Error al consultar la base de datos", service::listar);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crear(@RequestBody(required = false) Map<String, Object> body) {
        int filas = Guard.run("Error al guardar el paciente en la base de datos",
                () -> service.crear(Binds.orEmpty(body)));
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("mensaje", "Paciente registrado exitosamente");
        r.put("filasInsertadas", filas);
        return r;
    }

    @PutMapping("/{id}")
    public Map<String, String> actualizar(@PathVariable long id,
                                          @RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al actualizar datos", () -> service.actualizar(id, Binds.orEmpty(body)));
        return Map.of("mensaje", "Paciente actualizado exitosamente");
    }
}
