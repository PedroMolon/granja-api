package com.pedromolon.granjaapi.standard.importacao;

import java.math.BigDecimal;

public record MetricaCsv(int semana, BigDecimal pesoEsperadoG, BigDecimal pesoMinG, BigDecimal pesoMaxG,
                         BigDecimal energiaKjAveDia, BigDecimal consumoGAveDia, BigDecimal consumoAcumuladoG) {
}
