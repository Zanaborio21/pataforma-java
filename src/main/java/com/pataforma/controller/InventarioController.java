package com.pataforma.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.pataforma.common.Binds;
import com.pataforma.common.Guard;
import com.pataforma.service.InventarioService;

@RestController
@RequestMapping("/api/inventario")
public class InventarioController {

    private final InventarioService service;

    public InventarioController(InventarioService service) {
        this.service = service;
    }

    @GetMapping("/insumos")
    public List<Map<String, Object>> listarInsumos() {
        return Guard.run("Error al listar insumos clínicos.", service::listarInsumos);
    }

    @PostMapping("/insumos")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> crearInsumo(@RequestBody(required = false) Map<String, Object> body) {
        Guard.runVoid("Error al registrar el insumo.", () -> service.crearInsumo(Binds.orEmpty(body)));
        return Map.of("mensaje", "Insumo clínico registrado correctamente.");
    }

    @GetMapping("/lotes")
    public List<Map<String, Object>> listarLotes() {
        return Guard.run("Error al listar lotes de inventario.", service::listarLotes);
    }

    @PostMapping("/lotes")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> registrarLote(@RequestBody(required = false) Map<String, Object> body) {
        long idLote = Guard.run("Error al registrar el lote.", () -> service.registrarLote(Binds.orEmpty(body)));
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("mensaje", "Lote registrado correctamente.");
        r.put("id_lote", idLote);
        return r;
    }

    @PostMapping("/descuento-fifo")
    public Map<String, Object> descontarFifo(@RequestBody(required = false) Map<String, Object> body) {
        return Guard.run("Error al ejecutar el descuento FIFO.", () -> service.descontarFifo(Binds.orEmpty(body)));
    }

    @GetMapping("/alertas")
    public Map<String, Object> listarAlertas() {
        return Guard.run("Error al consultar alertas de inventario.", service::listarAlertas);
    }
}
