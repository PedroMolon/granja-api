package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.lote.SemanaRelatorioResponse;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Gráfico de peso real × esperado em SVG. Só entram no SVG números formatados aqui e rótulos fixos:
 * nenhum texto vindo do banco.
 */
final class GraficoPeso {

    private static final int LARGURA = 800;
    private static final int ALTURA = 360;
    private static final int ESQUERDA = 60;
    private static final int DIREITA = 780;
    private static final int TOPO = 40;
    private static final int BASE = 330;
    private static final int MAXIMO_DE_ROTULOS_X = 20;

    private static final String COR_REAL = "var(--lumo-primary-color)";
    private static final String COR_ESPERADO = "var(--lumo-secondary-text-color)";
    private static final String COR_FAIXA = "var(--lumo-primary-color-10pct)";
    private static final String COR_GRADE = "var(--lumo-contrast-20pct)";
    private static final String COR_FUNDO = "var(--lumo-base-color)";

    private GraficoPeso() {
    }

    static String svg(List<SemanaRelatorioResponse> semanas) {
        var svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\""
                .formatted(LARGURA, ALTURA))
                .append(" width=\"100%\" role=\"img\" font-size=\"12\" aria-label=\"")
                .append(descricao(semanas))
                .append("\">");
        if (!semanas.isEmpty()) {
            var escala = Escala.de(semanas);
            eixos(svg, semanas, escala);
            faixa(svg, semanas, escala);
            esperado(svg, semanas, escala);
            real(svg, semanas, escala);
            legenda(svg);
        }
        return svg.append("</svg>").toString();
    }

    private static String descricao(List<SemanaRelatorioResponse> semanas) {
        if (semanas.isEmpty()) {
            return "Gráfico de peso sem semanas";
        }
        return "Peso real, esperado e faixa em gramas, da semana %d à %d"
                .formatted(semanas.getFirst().semana(), semanas.getLast().semana());
    }

    private static void eixos(StringBuilder svg, List<SemanaRelatorioResponse> semanas, Escala escala) {
        var formato = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(LocalePtBr.PT_BR));
        for (long marca = escala.minimo; marca <= escala.maximo; marca += escala.passo) {
            String y = numero(escala.y(marca));
            svg.append("<line x1=\"%d\" y1=\"%s\" x2=\"%d\" y2=\"%s\" stroke=\"%s\"/>"
                    .formatted(ESQUERDA, y, DIREITA, y, COR_GRADE));
            svg.append("<text class=\"eixo-y\" x=\"%d\" y=\"%s\" text-anchor=\"end\" dominant-baseline=\"middle\" fill=\"%s\">%s</text>"
                    .formatted(ESQUERDA - 8, y, COR_ESPERADO, formato.format(marca)));
        }
        int salto = Math.ceilDiv(semanas.size(), MAXIMO_DE_ROTULOS_X);
        for (int i = 0; i < semanas.size(); i += salto) {
            int semana = semanas.get(i).semana();
            svg.append("<text class=\"eixo-x\" x=\"%s\" y=\"%d\" text-anchor=\"middle\" fill=\"%s\">%d</text>"
                    .formatted(numero(escala.x(semana)), BASE + 18, COR_ESPERADO, semana));
        }
    }

    private static void faixa(StringBuilder svg, List<SemanaRelatorioResponse> semanas, Escala escala) {
        var contorno = Stream.concat(
                pontos(semanas, escala, SemanaRelatorioResponse::pesoMaxG).stream(),
                pontos(semanas, escala, SemanaRelatorioResponse::pesoMinG).reversed().stream());
        svg.append("<polygon class=\"faixa\" points=\"%s\" fill=\"%s\"/>"
                .formatted(String.join(" ", contorno.toList()), COR_FAIXA));
    }

    private static void esperado(StringBuilder svg, List<SemanaRelatorioResponse> semanas, Escala escala) {
        svg.append("<polyline class=\"linha-esperado\" points=\"%s\" fill=\"none\" stroke=\"%s\" stroke-width=\"2\" stroke-dasharray=\"6 4\"/>"
                .formatted(String.join(" ", pontos(semanas, escala, SemanaRelatorioResponse::pesoEsperadoG)),
                        COR_ESPERADO));
    }

    /** Pontos "x,y" de uma série sem lacunas. Com uma semana só, vira um traço curto para aparecer. */
    private static List<String> pontos(List<SemanaRelatorioResponse> semanas, Escala escala,
            Function<SemanaRelatorioResponse, BigDecimal> valor) {
        if (semanas.size() == 1) {
            var unica = semanas.getFirst();
            double x = escala.x(unica.semana());
            String y = numero(escala.y(valor.apply(unica).doubleValue()));
            return List.of(numero(x - 20) + "," + y, numero(x + 20) + "," + y);
        }
        return semanas.stream()
                .map(s -> numero(escala.x(s.semana())) + "," + numero(escala.y(valor.apply(s).doubleValue())))
                .toList();
    }

    private static void real(StringBuilder svg, List<SemanaRelatorioResponse> semanas, Escala escala) {
        var caminho = new StringBuilder();
        var marcadores = new StringBuilder();
        boolean interrompida = true;
        for (var semana : semanas) {
            if (semana.pesoRealG() == null) {
                interrompida = true;
                continue;
            }
            String x = numero(escala.x(semana.semana()));
            String y = numero(escala.y(semana.pesoRealG().doubleValue()));
            caminho.append(interrompida ? "M" : "L").append(x).append(' ').append(y).append(' ');
            marcadores.append("<circle class=\"real\" cx=\"%s\" cy=\"%s\" r=\"4\" fill=\"%s\" stroke=\"%s\" stroke-width=\"2\"/>"
                    .formatted(x, y, semana.emAndamento() ? COR_FUNDO : COR_REAL, COR_REAL));
            interrompida = false;
        }
        if (!caminho.isEmpty()) {
            svg.append("<path class=\"linha-real\" d=\"%s\" fill=\"none\" stroke=\"%s\" stroke-width=\"2\"/>"
                    .formatted(caminho.toString().strip(), COR_REAL))
                    .append(marcadores);
        }
    }

    private static void legenda(StringBuilder svg) {
        svg.append("<line x1=\"60\" y1=\"16\" x2=\"84\" y2=\"16\" stroke=\"%s\" stroke-width=\"2\"/>".formatted(COR_REAL))
                .append("<text x=\"90\" y=\"20\" fill=\"%s\">Real</text>".formatted(COR_ESPERADO))
                .append("<line x1=\"140\" y1=\"16\" x2=\"164\" y2=\"16\" stroke=\"%s\" stroke-width=\"2\" stroke-dasharray=\"6 4\"/>"
                        .formatted(COR_ESPERADO))
                .append("<text x=\"170\" y=\"20\" fill=\"%s\">Esperado</text>".formatted(COR_ESPERADO))
                .append("<rect x=\"250\" y=\"10\" width=\"24\" height=\"12\" fill=\"%s\"/>".formatted(COR_FAIXA))
                .append("<text x=\"280\" y=\"20\" fill=\"%s\">Faixa</text>".formatted(COR_ESPERADO));
    }

    private static String numero(double valor) {
        return String.format(Locale.ROOT, "%.1f", valor);
    }

    /** Converte semana e gramas em coordenadas; o eixo de peso tem marcas em 1, 2 ou 5 × 10ⁿ. */
    private record Escala(int primeira, int ultima, long minimo, long maximo, long passo) {

        static Escala de(List<SemanaRelatorioResponse> semanas) {
            var valores = semanas.stream()
                    .flatMap(s -> Stream.of(s.pesoMinG(), s.pesoMaxG(), s.pesoEsperadoG(), s.pesoRealG()))
                    .filter(v -> v != null)
                    .mapToDouble(BigDecimal::doubleValue)
                    .summaryStatistics();
            double folga = Math.max((valores.getMax() - valores.getMin()) * 0.05, 1);
            double menor = Math.max(valores.getMin() - folga, 0);
            double maior = valores.getMax() + folga;
            long passo = passoRedondo((maior - menor) / 5);
            return new Escala(semanas.getFirst().semana(), semanas.getLast().semana(),
                    (long) Math.floor(menor / passo) * passo, (long) Math.ceil(maior / passo) * passo, passo);
        }

        private static long passoRedondo(double bruto) {
            long ordem = 1;
            while (ordem * 10 <= bruto) {
                ordem *= 10;
            }
            for (long fator : new long[]{1, 2, 5}) {
                if (fator * ordem >= bruto) {
                    return fator * ordem;
                }
            }
            return 10 * ordem;
        }

        double x(int semana) {
            if (primeira == ultima) {
                return (ESQUERDA + DIREITA) / 2.0;
            }
            // margem para os pontos das pontas não encostarem nos eixos
            return ESQUERDA + 15 + (double) (semana - primeira) / (ultima - primeira) * (DIREITA - ESQUERDA - 30);
        }

        double y(double gramas) {
            return BASE - (gramas - minimo) / (maximo - minimo) * (BASE - TOPO);
        }
    }
}
