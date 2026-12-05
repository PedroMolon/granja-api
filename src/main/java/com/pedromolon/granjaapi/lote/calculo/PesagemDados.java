package com.pedromolon.granjaapi.lote.calculo;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PesagemDados(LocalDate data, BigDecimal pesoMedioG, Integer tamanhoAmostra) {
}
