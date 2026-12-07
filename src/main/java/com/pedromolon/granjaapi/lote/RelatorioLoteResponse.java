package com.pedromolon.granjaapi.lote;

import java.time.LocalDate;
import java.util.List;

public record RelatorioLoteResponse(
        Long loteId,
        String codigo,
        Long standardId,
        String standardNome,
        StatusLote status,
        LocalDate dataAlojamento,
        LocalDate dataFinalizacao,
        LocalDate dataReferencia,
        int quantidadeInicial,
        List<SemanaRelatorioResponse> semanas) {
}
