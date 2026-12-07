package com.pedromolon.granjaapi.lote;

import java.time.LocalDate;

public record LoteRequest(Long standardId, String codigo, LocalDate dataAlojamento, Integer quantidadeInicial,
                          String galpao, String origem) {
}
