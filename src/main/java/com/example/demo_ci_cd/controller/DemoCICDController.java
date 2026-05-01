package com.example.demo_ci_cd.controller;

import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;


@RestController
public class DemoCICDController {

    @GetMapping("/hello")
    public ResponseEntity<String> sayHello(@RequestParam String name) {
        return ResponseEntity.of(Optional.of("Hello there! %s".formatted(name)));
    }
    
    
}
