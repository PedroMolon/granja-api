package com.pedromolon.granjaapi.mortalidade;

import java.time.LocalDate;

public record MortalidadeResponse(Long id, Long loteId, LocalDate data, int quantidade, String motivo) {
}
