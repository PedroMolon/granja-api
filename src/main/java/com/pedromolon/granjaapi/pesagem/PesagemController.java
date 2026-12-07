package com.pedromolon.granjaapi.pesagem;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/lotes/{loteId}/pesagens")
@RequiredArgsConstructor
public class PesagemController {

    private final PesagemService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PesagemResponse criar(@PathVariable Long loteId, @RequestBody PesagemRequest request) {
        return service.criar(loteId, request);
    }

    @GetMapping
    public List<PesagemResponse> listar(@PathVariable Long loteId) {
        return service.listar(loteId);
    }

    @DeleteMapping("/{pesagemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long loteId, @PathVariable Long pesagemId) {
        service.excluir(loteId, pesagemId);
    }
}
