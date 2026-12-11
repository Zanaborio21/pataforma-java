package com.pataforma.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.pataforma.common.Binds;
import com.pataforma.common.Guard;
import com.pataforma.service.LiquidacionService;

@RestController
@RequestMapping("/api/liquidaciones")
public class LiquidacionController {

    private final LiquidacionService service;

    public LiquidacionController(LiquidacionService service) {
        this.service = service;
    }

    @GetMapping("/pendientes")
    public List<Map<String, Object>> pendientes() {
        return Guard.run("Error al listar citas pendientes de liquidación.", service::citasPendientes);
    }

    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(required = false) String desde,
                                            @RequestParam(required = false) String hasta) {
        return Guard.run("Error al listar liquidaciones.", () -> service.listar(desde, hasta));
    }

    @GetMapping("/{id}")
    public Map<String, Object> detalle(@PathVariable long id) {
        return Guard.run("Error al obtener el detalle de la liquidación.", () -> service.detalle(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> generar(@RequestBody(required = false) Map<String, Object> body) {
        return Guard.run("Error al generar la liquidación interna.", () -> service.generar(Binds.orEmpty(body)));
    }
}
