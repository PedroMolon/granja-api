package com.pedromolon.granjaapi.lote.calculo;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LoteDados(LocalDate dataAlojamento, int quantidadeInicial, BigDecimal toleranciaPercentual) {
}
