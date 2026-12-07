package com.pedromolon.granjaapi.lote;

import java.time.LocalDate;

public record FinalizarLoteRequest(LocalDate dataFinalizacao) {
}
