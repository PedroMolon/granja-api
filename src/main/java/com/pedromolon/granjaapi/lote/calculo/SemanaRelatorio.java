package com.pedromolon.granjaapi.lote.calculo;

import java.math.BigDecimal;

public record SemanaRelatorio(
        int semana,
        BigDecimal pesoRealG,                 // null se SEM_PESAGEM
        BigDecimal pesoEsperadoG,
        BigDecimal pesoMinG,                  // faixa efetiva usada
        BigDecimal pesoMaxG,
        BigDecimal diferencaG,                // null se SEM_PESAGEM
        BigDecimal diferencaPercentual,       // null se SEM_PESAGEM
        StatusPeso status,
        int avesVivas,
        BigDecimal mortalidadeAcumuladaPercentual) {
}
