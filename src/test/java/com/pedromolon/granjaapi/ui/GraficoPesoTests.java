package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.lote.SemanaRelatorioResponse;
import com.pedromolon.granjaapi.lote.calculo.StatusPeso;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class GraficoPesoTests {

    @Test
    void listaVaziaDevolveUmSvgSemPontos() {
        String svg = GraficoPeso.svg(List.of());

        assertThat(svg).startsWith("<svg").endsWith("</svg>");
        assertThat(pontosReais(svg)).isZero();
    }

    @Test
    void temViewBoxLarguraTotalEPapelDeImagem() {
        String svg = GraficoPeso.svg(List.of(semana(1, "76", false)));

        assertThat(svg).contains("viewBox=\"", "width=\"100%\"", "role=\"img\"", "aria-label=\"");
    }

    @Test
    void desenhaUmPontoPorSemanaPesadaEInterrompeALinhaNasOutras() {
        String svg = GraficoPeso.svg(List.of(
                semana(1, "76", false), semana(2, "118", false), semana(3, null, false), semana(4, "260", false)));

        assertThat(pontosReais(svg)).isEqualTo(3);
        var linha = Pattern.compile("class=\"linha-real\" d=\"([^\"]*)\"").matcher(svg);
        assertThat(linha.find()).isTrue();
        assertThat(linha.group(1).chars().filter(c -> c == 'M').count()).isEqualTo(2);
    }

    @Test
    void semNenhumaPesagemNaoTemPonto() {
        String svg = GraficoPeso.svg(List.of(semana(1, null, false), semana(2, null, true)));

        assertThat(pontosReais(svg)).isZero();
        assertThat(svg).doesNotContain("class=\"linha-real\"", "NaN", "Infinity");
    }

    @Test
    void soASemanaEmAndamentoTemOMioloVazio() {
        String svg = GraficoPeso.svg(List.of(semana(1, "76", false), semana(2, "118", true)));

        assertThat(contar(svg, "<circle class=\"real\"[^>]*fill=\"var\\(--lumo-base-color\\)\"")).isOne();
        assertThat(contar(svg, "<circle class=\"real\"[^>]*fill=\"var\\(--lumo-primary-color\\)\"")).isOne();
    }

    @Test
    void oEixoDePesoCobreOsDadosComFolga() {
        // dados entre 71 g (mínimo) e 2500 g (real)
        String svg = GraficoPeso.svg(List.of(semana(1, "76", false), semana(2, "2500", false)));

        var marcas = new ArrayList<Integer>();
        var texto = Pattern.compile("<text class=\"eixo-y\"[^>]*>([^<]*)</text>").matcher(svg);
        while (texto.find()) {
            marcas.add(Integer.parseInt(texto.group(1).replace(".", "")));
        }
        assertThat(marcas).hasSizeBetween(3, 10).isSorted();
        assertThat(marcas.getFirst()).isBetween(0, 71);
        assertThat(marcas.getLast()).isBetween(2500, 3100);
    }

    @Test
    void foraDasTagsSoHaNumerosEALegenda() {
        String svg = GraficoPeso.svg(List.of(semana(1, "76", false), semana(2, null, true)));

        String fora = svg.replaceAll("<[^<>]*>", " ");
        assertThat(fora).doesNotContain("<", "&");
        assertThat(fora.replace("Real", "").replace("Esperado", "").replace("Faixa", ""))
                .matches("[0-9. ]*");
    }

    private static int pontosReais(String svg) {
        return contar(svg, "<circle class=\"real\"");
    }

    private static int contar(String texto, String regex) {
        return (int) Pattern.compile(regex).matcher(texto).results().count();
    }

    private static SemanaRelatorioResponse semana(int numero, String real, boolean emAndamento) {
        return new SemanaRelatorioResponse(numero, real == null ? null : new BigDecimal(real),
                new BigDecimal("75"), new BigDecimal("71"), new BigDecimal("79"), null, null,
                real == null ? StatusPeso.SEM_PESAGEM : StatusPeso.DENTRO, 1000, BigDecimal.ZERO, emAndamento);
    }
}
