package com.pedromolon.granjaapi.lote;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RelatorioLoteController {

    private final RelatorioLoteService service;

    @GetMapping("/lotes/{id}/relatorio")
    public RelatorioLoteResponse gerar(@PathVariable Long id) {
        return service.gerar(id);
    }
}
