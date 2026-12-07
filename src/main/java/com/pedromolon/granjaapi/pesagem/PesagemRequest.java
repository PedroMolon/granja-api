package com.pedromolon.granjaapi.pesagem;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PesagemRequest(LocalDate data, BigDecimal pesoMedioG, Integer tamanhoAmostra, String observacao) {
}
