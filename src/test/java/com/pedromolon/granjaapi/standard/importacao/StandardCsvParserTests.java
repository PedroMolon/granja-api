package com.pedromolon.granjaapi.standard.importacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class StandardCsvParserTests {

    private static final String COMPLETO =
            "semana,peso_esperado_g,peso_min_g,peso_max_g,energia_kj_ave_dia,consumo_g_ave_dia,consumo_acumulado_g\n";

    @Test
    void leOManualLohmannInteiro() throws IOException {
        List<MetricaCsv> metricas;
        try (InputStream csv = getClass().getResourceAsStream("/standards/lohmann_brown_lite.csv")) {
            metricas = StandardCsvParser.ler(csv);
        }

        assertThat(metricas).hasSize(95);
        assertMetrica(metricas.get(0), 1, "75", "72", "78", "132", "11", "77");
        assertMetrica(metricas.get(4), 5, "360", "347", "373", "399", "35", "791");
        assertMetrica(metricas.get(18), 19, "1521", "1468", "1574", "912", "80", "6839");
        assertMetrica(metricas.get(19), 20, "1604", "1548", "1660", null, null, null);
        assertMetrica(metricas.get(94), 95, "2022", "1951", "2093", null, null, null);
    }

    @Test
    void aceitaFormatoDoExcelBrasileiro() {
        var metricas = ler("﻿semana;peso_esperado_g;peso_min_g;peso_max_g\r\n"
                + "1;360,5;347,25;373.75\r\n"
                + ";;;\r\n"
                + "\r\n");

        assertThat(metricas).hasSize(1);
        assertMetrica(metricas.get(0), 1, "360.5", "347.25", "373.75", null, null, null);
    }

    @Test
    void aceitaColunasForaDeOrdemECabecalhoComMaiusculasEEspacos() {
        var metricas = ler(" PESO_MAX_G , Semana,PESO_ESPERADO_G, peso_min_g \n78,1,75,72\n");

        assertMetrica(metricas.get(0), 1, "75", "72", "78", null, null, null);
    }

    @Test
    void aceitaSomenteColunasObrigatoriasERemoveAspasEEspacos() {
        var metricas = ler("\"semana\",\"peso_esperado_g\"\n \"1\" , \"75\" \n");

        assertMetrica(metricas.get(0), 1, "75", null, null, null, null, null);
    }

    @Test
    void devolveOrdenadoPorSemana() {
        var metricas = ler("semana,peso_esperado_g\n2,125\n1,75\n");

        assertThat(metricas).extracting(MetricaCsv::semana).containsExactly(1, 2);
    }

    @Test
    void cabecalhoComCelulaVaziaTemMensagemPropria() {
        assertThatThrownBy(() -> ler("semana;peso_esperado_g;\n1;75;\n"))
                .isInstanceOf(CsvInvalidoException.class)
                .hasMessage("Linha 1: cabeçalho com coluna vazia (separador sobrando no fim?)");
    }

    @Test
    void aceitaOMaximoDe200Semanas() {
        var metricas = ler(csvComSemanas(200));

        assertThat(metricas).hasSize(200);
    }

    @Test
    void rejeita201SemanasCitandoALinhaEOLimite() {
        assertThatThrownBy(() -> ler(csvComSemanas(201)))
                .isInstanceOf(CsvInvalidoException.class)
                .hasMessage("Linha 202: semana acima do máximo de 200 (201)");
    }

    @Test
    void rejeitaSemanaMuitoAcimaDoMaximoPeloLimite() {
        assertThatThrownBy(() -> ler("semana,peso_esperado_g\n999999,75\n"))
                .isInstanceOf(CsvInvalidoException.class)
                .hasMessage("Linha 2: semana acima do máximo de 200 (999999)");
    }

    static List<Arguments> arquivosInvalidos() {
        String simples = "semana,peso_esperado_g\n";
        return List.of(
                caso("coluna obrigatória ausente", "semana,peso_min_g\n1,72\n", 1),
                caso("coluna desconhecida", "semana,peso_esperado_g,cor\n1,75,x\n", 1),
                caso("coluna repetida", "semana,peso_esperado_g,SEMANA\n1,75,1\n", 1),
                caso("arquivo vazio", "", 1),
                caso("só o BOM", "﻿", 1),
                caso("sem linhas de dados", simples + "\n,\n", 1),
                caso("semana duplicada", simples + "1,75\n\n1,80\n", 4),
                caso("semana faltando", simples + "1,75\n2,125\n4,270\n", 4),
                caso("não começa na semana 1", simples + "2,125\n3,190\n", 2),
                caso("semana 0", simples + "0,75\n", 2),
                caso("semana não inteira", simples + "1.0,75\n", 2),
                caso("peso não numérico", simples + "1,abc\n", 2),
                caso("peso vazio", simples + "1,\n", 2),
                caso("peso zero", simples + "1,0\n", 2),
                caso("peso negativo", simples + "1,-75\n", 2),
                caso("mais de 2 casas", simples + "1,75.123\n", 2),
                caso("valor >= 1.000.000", simples + "1,1000000\n", 2),
                caso("só mínimo", COMPLETO + "1,75,72,,,,\n", 2),
                caso("só máximo", COMPLETO + "1,75,,78,,,\n", 2),
                caso("mínimo zero", COMPLETO + "1,75,0,78,,,\n", 2),
                caso("esperado abaixo da faixa", COMPLETO + "1,70,72,78,,,\n", 2),
                caso("esperado acima da faixa", COMPLETO + "1,80,72,78,,,\n", 2),
                caso("energia negativa", COMPLETO + "1,75,,,-1,,\n", 2),
                caso("consumo negativo", COMPLETO + "1,75,,,,-1,\n", 2),
                caso("acumulado negativo", COMPLETO + "1,75,,,,,-1\n", 2),
                caso("separador de milhar", "semana;peso_esperado_g\n1;1.234,5\n", 2),
                caso("vírgula decimal com separador vírgula", simples + "1,360,5\n", 2),
                caso("faltam células", COMPLETO + "1,75\n", 2));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("arquivosInvalidos")
    void rejeitaArquivoInvalidoCitandoALinha(String nome, String csv, int linha) {
        assertThatThrownBy(() -> ler(csv))
                .isInstanceOf(CsvInvalidoException.class)
                .hasMessageStartingWith("Linha " + linha + ": ");
    }

    private static Arguments caso(String nome, String csv, int linha) {
        return Arguments.of(nome, csv, linha);
    }

    private static String csvComSemanas(int total) {
        return IntStream.rangeClosed(1, total)
                .mapToObj(semana -> semana + ",75\n")
                .collect(Collectors.joining("", "semana,peso_esperado_g\n", ""));
    }

    private static List<MetricaCsv> ler(String csv) {
        return StandardCsvParser.ler(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private static void assertMetrica(MetricaCsv metrica, int semana, String... valores) {
        assertThat(metrica.semana()).isEqualTo(semana);
        var obtidos = new BigDecimal[] {metrica.pesoEsperadoG(), metrica.pesoMinG(), metrica.pesoMaxG(),
                metrica.energiaKjAveDia(), metrica.consumoGAveDia(), metrica.consumoAcumuladoG()};
        for (int i = 0; i < obtidos.length; i++) {
            if (valores[i] == null) {
                assertThat(obtidos[i]).isNull();
            } else {
                assertThat(obtidos[i]).isEqualByComparingTo(valores[i]);
            }
        }
    }
}
