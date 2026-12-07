package com.pedromolon.granjaapi.mortalidade;

import java.time.LocalDate;

public record MortalidadeRequest(LocalDate data, Integer quantidade, String motivo) {
}
