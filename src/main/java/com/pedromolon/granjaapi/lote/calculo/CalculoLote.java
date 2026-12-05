package com.pedromolon.granjaapi.lote.calculo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/** Calcula o relatório semanal do lote (seção 6 do design). Nada daqui é gravado. */
public final class CalculoLote {

    public static final BigDecimal TOLERANCIA_PADRAO_PERCENTUAL = new BigDecimal("5");

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int ESCALA = 2;
    private static final int DIAS_POR_SEMANA = 7;

    private CalculoLote() {
    }

    public static int semanaDe(LocalDate dataAlojamento, LocalDate data) {
        if (data.isBefore(dataAlojamento)) {
            throw new IllegalArgumentException("Data anterior ao alojamento: " + data);
        }
        return Math.toIntExact(ChronoUnit.DAYS.between(dataAlojamento, data) / DIAS_POR_SEMANA) + 1;
    }

    public static List<SemanaRelatorio> calcular(LoteDados lote, List<MetricaDados> metricas,
            List<PesagemDados> pesagens, List<MortalidadeDados> mortes, LocalDate referencia) {
        LocalDate alojamento = lote.dataAlojamento();
        if (referencia.isBefore(alojamento)) {
            return List.of();
        }
        int ultimaSemana = semanaDe(alojamento, referencia);
        List<PesagemDados> pesagensValidas = pesagens.stream()
                .filter(p -> dentroDoPeriodo(p.data(), alojamento, referencia))
                .toList();
        List<MortalidadeDados> mortesValidas = mortes.stream()
                .filter(m -> dentroDoPeriodo(m.data(), alojamento, referencia))
                .toList();

        // semanas além do standard não têm métrica, então o filtro já limita o relatório
        return metricas.stream()
                .filter(m -> m.semana() >= 1 && m.semana() <= ultimaSemana)
                .sorted(Comparator.comparingInt(MetricaDados::semana))
                .map(m -> linha(lote, m, pesagensValidas, mortesValidas))
                .toList();
    }

    private static SemanaRelatorio linha(LoteDados lote, MetricaDados metrica,
            List<PesagemDados> pesagens, List<MortalidadeDados> mortes) {
        BigDecimal esperado = arredondar(metrica.pesoEsperadoG());

        boolean manualTemFaixa = metrica.pesoMinG() != null && metrica.pesoMaxG() != null;
        BigDecimal tolerancia = lote.toleranciaPercentual() != null
                ? lote.toleranciaPercentual()
                : TOLERANCIA_PADRAO_PERCENTUAL;
        BigDecimal minimo = arredondar(manualTemFaixa
                ? metrica.pesoMinG()
                : percentualDe(metrica.pesoEsperadoG(), CEM.subtract(tolerancia)));
        BigDecimal maximo = arredondar(manualTemFaixa
                ? metrica.pesoMaxG()
                : percentualDe(metrica.pesoEsperadoG(), CEM.add(tolerancia)));

        BigDecimal real = pesoReal(lote.dataAlojamento(), metrica.semana(), pesagens);
        BigDecimal diferenca = null;
        BigDecimal diferencaPercentual = null;
        StatusPeso status = StatusPeso.SEM_PESAGEM;
        if (real != null) {
            diferenca = real.subtract(esperado);
            diferencaPercentual = proporcaoPercentual(diferenca, esperado);
            status = status(real, minimo, maximo);
        }

        LocalDate fimDaSemana = lote.dataAlojamento().plusDays((long) DIAS_POR_SEMANA * metrica.semana() - 1);
        int mortesAcumuladas = mortes.stream()
                .filter(m -> !m.data().isAfter(fimDaSemana))
                .mapToInt(MortalidadeDados::quantidade)
                .sum();

        return new SemanaRelatorio(metrica.semana(), real, esperado, minimo, maximo,
                diferenca, diferencaPercentual, status,
                lote.quantidadeInicial() - mortesAcumuladas,
                proporcaoPercentual(BigDecimal.valueOf(mortesAcumuladas),
                        BigDecimal.valueOf(lote.quantidadeInicial())));
    }

    /** Média ponderada pela amostra (nula conta como 1), ou null se a semana não tem pesagem. */
    private static BigDecimal pesoReal(LocalDate alojamento, int semana, List<PesagemDados> pesagens) {
        BigDecimal soma = BigDecimal.ZERO;
        long pesoTotal = 0;
        for (PesagemDados pesagem : pesagens) {
            if (semanaDe(alojamento, pesagem.data()) == semana) {
                int amostra = pesagem.tamanhoAmostra() != null ? pesagem.tamanhoAmostra() : 1;
                soma = soma.add(pesagem.pesoMedioG().multiply(BigDecimal.valueOf(amostra)));
                pesoTotal += amostra;
            }
        }
        return pesoTotal == 0 ? null : soma.divide(BigDecimal.valueOf(pesoTotal), ESCALA, RoundingMode.HALF_UP);
    }

    private static StatusPeso status(BigDecimal real, BigDecimal minimo, BigDecimal maximo) {
        if (real.compareTo(minimo) < 0) {
            return StatusPeso.ABAIXO;
        }
        return real.compareTo(maximo) > 0 ? StatusPeso.ACIMA : StatusPeso.DENTRO;
    }

    private static boolean dentroDoPeriodo(LocalDate data, LocalDate inicio, LocalDate fim) {
        return !data.isBefore(inicio) && !data.isAfter(fim);
    }

    private static BigDecimal percentualDe(BigDecimal valor, BigDecimal percentual) {
        return valor.multiply(percentual).movePointLeft(2);
    }

    private static BigDecimal proporcaoPercentual(BigDecimal parte, BigDecimal total) {
        return parte.multiply(CEM).divide(total, ESCALA, RoundingMode.HALF_UP);
    }

    private static BigDecimal arredondar(BigDecimal valor) {
        return valor.setScale(ESCALA, RoundingMode.HALF_UP);
    }
}
