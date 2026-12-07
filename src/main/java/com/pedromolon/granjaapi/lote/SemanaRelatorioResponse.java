package com.pedromolon.granjaapi.lote;

import com.pedromolon.granjaapi.lote.calculo.StatusPeso;

import java.math.BigDecimal;

public record SemanaRelatorioResponse(
        int semana,
        BigDecimal pesoRealG,
        BigDecimal pesoEsperadoG,
        BigDecimal pesoMinG,
        BigDecimal pesoMaxG,
        BigDecimal diferencaG,
        BigDecimal diferencaPercentual,
        StatusPeso status,
        int avesVivas,
        BigDecimal mortalidadeAcumuladaPercentual,
        boolean emAndamento) {
}
