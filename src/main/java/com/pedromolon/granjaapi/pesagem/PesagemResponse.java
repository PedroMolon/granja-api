package com.pedromolon.granjaapi.pesagem;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PesagemResponse(Long id, Long loteId, LocalDate data, BigDecimal pesoMedioG, Integer tamanhoAmostra,
                              String observacao) {
}
