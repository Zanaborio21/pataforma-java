package com.pataforma.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/test")
    public Map<String, String> test() {
        return Map.of("mensaje", "API de PATAFORMA funcionando correctamente");
    }
}
