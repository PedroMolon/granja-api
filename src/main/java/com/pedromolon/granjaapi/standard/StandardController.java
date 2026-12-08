package com.pedromolon.granjaapi.standard;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/standards")
@RequiredArgsConstructor
public class StandardController {

    private final StandardService service;

    @GetMapping
    public List<StandardResponse> listar() {
        return service.listar();
    }
}
