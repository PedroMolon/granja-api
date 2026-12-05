package com.pedromolon.granjaapi.lote.calculo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CalculoLoteTests {

    private static final LocalDate ALOJAMENTO = LocalDate.parse("2026-01-05");
    private static final LoteDados LOTE = new LoteDados(ALOJAMENTO, 1000, null);
    private static final List<MetricaDados> LOHMANN = List.of(
            metrica(1, "75", "72", "78"),
            metrica(2, "125", "121", "129"),
            metrica(3, "190", "183", "197"),
            metrica(4, "270", "261", "279"),
            metrica(5, "360", "347", "373"),
            metrica(6, "465", "449", "481"));

    @Test
    void semanaComecaEmUmEMudaACadaSeteDias() {
        assertThat(CalculoLote.semanaDe(ALOJAMENTO, ALOJAMENTO)).isEqualTo(1);
        assertThat(CalculoLote.semanaDe(ALOJAMENTO, ALOJAMENTO.plusDays(6))).isEqualTo(1);
        assertThat(CalculoLote.semanaDe(ALOJAMENTO, ALOJAMENTO.plusDays(7))).isEqualTo(2);
        assertThat(CalculoLote.semanaDe(ALOJAMENTO, ALOJAMENTO.plusDays(29))).isEqualTo(5);
    }

    @Test
    void semanaDeRejeitaDataAnteriorAoAlojamento() {
        assertThatThrownBy(() -> CalculoLote.semanaDe(ALOJAMENTO, ALOJAMENTO.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pesoRealEPonderadoPelaAmostra() {
        var semana5 = semana(5, calcular(List.of(
                pesagem("2026-02-03", "350", 50),
                pesagem("2026-02-05", "370", 150))));

        assertThat(semana5.pesoRealG()).isEqualTo(new BigDecimal("365.00"));
    }

    @Test
    void amostraNulaContaComoUm() {
        var semana5 = semana(5, calcular(List.of(
                pesagem("2026-02-03", "350", null),
                pesagem("2026-02-05", "370", null))));

        assertThat(semana5.pesoRealG()).isEqualTo(new BigDecimal("360.00"));
    }

    @Test
    void informaStatusEDiferencaComEscalaDois() {
        var semana5 = semana(5, calcular(List.of(pesagem("2026-02-03", "350", null))));

        assertThat(semana5.status()).isEqualTo(StatusPeso.DENTRO);
        assertThat(semana5.pesoEsperadoG()).isEqualTo(new BigDecimal("360.00"));
        assertThat(semana5.pesoMinG()).isEqualTo(new BigDecimal("347.00"));
        assertThat(semana5.pesoMaxG()).isEqualTo(new BigDecimal("373.00"));
        assertThat(semana5.diferencaG()).isEqualTo(new BigDecimal("-10.00"));
        assertThat(semana5.diferencaPercentual()).isEqualTo(new BigDecimal("-2.78"));
    }

    @Test
    void limitesDaFaixaSaoInclusivos() {
        assertThat(statusNaSemana5("347")).isEqualTo(StatusPeso.DENTRO);
        assertThat(statusNaSemana5("373")).isEqualTo(StatusPeso.DENTRO);
        assertThat(statusNaSemana5("346")).isEqualTo(StatusPeso.ABAIXO);
        assertThat(statusNaSemana5("374")).isEqualTo(StatusPeso.ACIMA);
    }

    @Test
    void semanaSemPesagemMantemEsperadoEFaixa() {
        var relatorio = calcular(List.of(
                pesagem("2026-01-06", "75", null),
                pesagem("2026-01-27", "270", null)));

        assertThat(relatorio).hasSize(5);
        for (int numero : new int[] {2, 3, 5}) {
            var linha = semana(numero, relatorio);
            assertThat(linha.status()).isEqualTo(StatusPeso.SEM_PESAGEM);
            assertThat(linha.pesoRealG()).isNull();
            assertThat(linha.diferencaG()).isNull();
            assertThat(linha.diferencaPercentual()).isNull();
            assertThat(linha.pesoEsperadoG()).isNotNull();
            assertThat(linha.pesoMinG()).isNotNull();
            assertThat(linha.pesoMaxG()).isNotNull();
            assertThat(linha.avesVivas()).isEqualTo(1000);
            assertThat(linha.mortalidadeAcumuladaPercentual()).isEqualTo(new BigDecimal("0.00"));
        }
    }

    @Test
    void semFaixaNoManualUsaToleranciaPadrao() {
        var linha = semana5SemFaixa(null, "340");

        assertThat(linha.pesoMinG()).isEqualTo(new BigDecimal("342.00"));
        assertThat(linha.pesoMaxG()).isEqualTo(new BigDecimal("378.00"));
        assertThat(linha.status()).isEqualTo(StatusPeso.ABAIXO);
    }

    @Test
    void semFaixaNoManualUsaToleranciaDoStandard() {
        var linha = semana5SemFaixa(new BigDecimal("10"), "340");

        assertThat(linha.pesoMinG()).isEqualTo(new BigDecimal("324.00"));
        assertThat(linha.pesoMaxG()).isEqualTo(new BigDecimal("396.00"));
        assertThat(linha.status()).isEqualTo(StatusPeso.DENTRO);
    }

    @Test
    void descontaMortalidadeAcumuladaDasAvesVivas() {
        var relatorio = CalculoLote.calcular(LOTE, LOHMANN, List.of(),
                List.of(morte("2026-01-07", 10), morte("2026-01-14", 5)), ALOJAMENTO.plusDays(14));

        assertMortalidade(semana(1, relatorio), 990, "1.00");
        assertMortalidade(semana(2, relatorio), 985, "1.50");
        assertMortalidade(semana(3, relatorio), 985, "1.50");
    }

    @Test
    void setimoDiaAindaContaEOitavoVaiParaASemanaSeguinte() {
        var relatorio = CalculoLote.calcular(LOTE, LOHMANN, List.of(),
                List.of(morte("2026-01-11", 10), morte("2026-01-12", 5)), ALOJAMENTO.plusDays(7));

        assertMortalidade(semana(1, relatorio), 990, "1.00");
        assertMortalidade(semana(2, relatorio), 985, "1.50");
    }

    @Test
    void ignoraMortesForaDoPeriodo() {
        var referencia = ALOJAMENTO.plusDays(7);
        var relatorio = CalculoLote.calcular(LOTE, LOHMANN, List.of(),
                List.of(morte("2026-01-04", 10), morte("2026-01-13", 5)), referencia);

        assertMortalidade(semana(2, relatorio), 1000, "0.00");
    }

    @Test
    void paraNaUltimaSemanaDoStandard() {
        var relatorio = CalculoLote.calcular(LOTE, LOHMANN, List.of(), List.of(), ALOJAMENTO.plusWeeks(9));

        assertThat(relatorio).extracting(SemanaRelatorio::semana).containsExactly(1, 2, 3, 4, 5, 6);
    }

    @Test
    void paraNaSemanaDaReferencia() {
        var relatorio = CalculoLote.calcular(LOTE, LOHMANN, List.of(), List.of(), ALOJAMENTO.plusDays(14));

        assertThat(relatorio).extracting(SemanaRelatorio::semana).containsExactly(1, 2, 3);
    }

    @Test
    void referenciaAnteriorAoAlojamentoDevolveListaVazia() {
        assertThat(CalculoLote.calcular(LOTE, LOHMANN, List.of(), List.of(), ALOJAMENTO.minusDays(1)))
                .isEmpty();
    }

    @Test
    void omiteSemanaSemMetrica() {
        var metricas = List.of(LOHMANN.get(3), LOHMANN.get(0), LOHMANN.get(1));

        var relatorio = CalculoLote.calcular(LOTE, metricas, List.of(), List.of(), ALOJAMENTO.plusWeeks(5));

        assertThat(relatorio).extracting(SemanaRelatorio::semana).containsExactly(1, 2, 4);
    }

    @Test
    void ignoraPesagensForaDoPeriodo() {
        // referência 2026-02-03: a pesagem de 02-05 é da mesma semana 5, mas posterior
        var relatorio = CalculoLote.calcular(LOTE, LOHMANN, List.of(
                pesagem("2026-01-04", "999", null),
                pesagem("2026-02-03", "350", null),
                pesagem("2026-02-05", "999", null)), List.of(), LocalDate.parse("2026-02-03"));

        assertThat(semana(1, relatorio).status()).isEqualTo(StatusPeso.SEM_PESAGEM);
        assertThat(semana(5, relatorio).pesoRealG()).isEqualTo(new BigDecimal("350.00"));
    }

    @Test
    void naoDependeDaOrdemNemAlteraAsListas() {
        var pesagens = List.of(
                pesagem("2026-02-05", "370", 150),
                pesagem("2026-01-06", "75", null),
                pesagem("2026-02-03", "350", 50));
        var invertidas = new ArrayList<>(pesagens).reversed();
        var original = List.copyOf(pesagens);

        assertThat(calcular(pesagens)).isEqualTo(calcular(invertidas));
        assertThat(pesagens).isEqualTo(original);
    }

    private static MetricaDados metrica(int semana, String esperado, String min, String max) {
        return new MetricaDados(semana, new BigDecimal(esperado), new BigDecimal(min), new BigDecimal(max));
    }

    private static PesagemDados pesagem(String data, String peso, Integer amostra) {
        return new PesagemDados(LocalDate.parse(data), new BigDecimal(peso), amostra);
    }

    private static MortalidadeDados morte(String data, int quantidade) {
        return new MortalidadeDados(LocalDate.parse(data), quantidade);
    }

    /** Relatório do lote padrão com referência no último dia da semana 5. */
    private static List<SemanaRelatorio> calcular(List<PesagemDados> pesagens) {
        return CalculoLote.calcular(LOTE, LOHMANN, pesagens, List.of(), ALOJAMENTO.plusDays(34));
    }

    private static SemanaRelatorio semana(int numero, List<SemanaRelatorio> relatorio) {
        return relatorio.stream().filter(linha -> linha.semana() == numero).findFirst().orElseThrow();
    }

    private static StatusPeso statusNaSemana5(String peso) {
        return semana(5, calcular(List.of(pesagem("2026-02-03", peso, null)))).status();
    }

    private static SemanaRelatorio semana5SemFaixa(BigDecimal tolerancia, String peso) {
        var lote = new LoteDados(ALOJAMENTO, 1000, tolerancia);
        var metricas = List.of(new MetricaDados(5, new BigDecimal("360"), null, null));
        return semana(5, CalculoLote.calcular(lote, metricas,
                List.of(pesagem("2026-02-03", peso, null)), List.of(), ALOJAMENTO.plusDays(34)));
    }

    private static void assertMortalidade(SemanaRelatorio linha, int avesVivas, String percentual) {
        assertThat(linha.avesVivas()).isEqualTo(avesVivas);
        assertThat(linha.mortalidadeAcumuladaPercentual()).isEqualTo(new BigDecimal(percentual));
    }
}
