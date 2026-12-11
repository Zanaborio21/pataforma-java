package com.pataforma.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.pataforma.common.Binds;
import com.pataforma.common.Guard;
import com.pataforma.service.HistoriaService;

@RestController
@RequestMapping("/api/historias")
public class HistoriaController {

    private final HistoriaService service;

    public HistoriaController(HistoriaService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> crear(@RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error interno al guardar la historia.", () -> service.crear(Binds.orEmpty(body)));
        return Map.of("mensaje", "Historia clínica guardada correctamente.");
    }

    @GetMapping("/cita/{idCita}")
    public Map<String, Object> porCita(@PathVariable long idCita) {
        return Guard.run("Error interno al consultar la historia.", () -> service.obtenerPorCita(idCita));
    }

    @GetMapping("/paciente/{idPaciente}")
    public List<Map<String, Object>> porPaciente(@PathVariable long idPaciente) {
        return Guard.run("Error interno al consultar el historial.", () -> service.obtenerPorPaciente(idPaciente));
    }
}
