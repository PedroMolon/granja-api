package com.pedromolon.granjaapi.lote;

import java.time.LocalDate;

public record LoteResponse(Long id, Long standardId, String standardNome, String codigo, LocalDate dataAlojamento,
                           int quantidadeInicial, StatusLote status, LocalDate dataFinalizacao,
                           String galpao, String origem) {
}
