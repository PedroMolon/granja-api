package com.pedromolon.granjaapi.standard.importacao;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;

@RestController
@RequiredArgsConstructor
public class StandardImportacaoController {

    private final StandardImportacaoService service;

    @PostMapping(path = "/empresas/{empresaId}/standards/importacao", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResultadoImportacao> importar(
            @PathVariable Long empresaId,
            @RequestParam String nome,
            @RequestParam(required = false) BigDecimal toleranciaPercentual,
            @RequestParam("arquivo") MultipartFile arquivo) throws IOException {
        try (InputStream csv = arquivo.getInputStream()) {
            ResultadoImportacao resultado = service.importar(empresaId, nome, toleranciaPercentual, csv);
            HttpStatus status = resultado.criado() ? HttpStatus.CREATED : HttpStatus.OK;
            return ResponseEntity.status(status).body(resultado);
        }
    }
}
