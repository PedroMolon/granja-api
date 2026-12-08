package com.pedromolon.granjaapi.lote;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/lotes")
@RequiredArgsConstructor
public class LoteController {

    private final LoteService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoteResponse criar(@RequestBody LoteRequest request) {
        return service.criar(request);
    }

    @GetMapping
    public List<LoteResponse> listar(@RequestParam(required = false) StatusLote status) {
        return service.listar(status);
    }

    @GetMapping("/{id}")
    public LoteResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PutMapping("/{id}")
    public LoteResponse editar(@PathVariable Long id, @RequestBody LoteRequest request) {
        return service.editar(id, request);
    }

    @PostMapping("/{id}/finalizacao")
    public LoteResponse finalizar(@PathVariable Long id,
                                  @RequestBody(required = false) FinalizarLoteRequest request) {
        return service.finalizar(id, request == null ? null : request.dataFinalizacao());
    }
}
