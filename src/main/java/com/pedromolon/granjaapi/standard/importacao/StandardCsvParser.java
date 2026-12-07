package com.pedromolon.granjaapi.standard.importacao;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Lê e valida o CSV de um standard (seção 7 do design). Falha na primeira violação. */
public final class StandardCsvParser {

    public static final int MAX_SEMANAS = 200;

    private static final String SEMANA = "semana";
    private static final String ESPERADO = "peso_esperado_g";
    private static final String MINIMO = "peso_min_g";
    private static final String MAXIMO = "peso_max_g";
    private static final String ENERGIA = "energia_kj_ave_dia";
    private static final String CONSUMO = "consumo_g_ave_dia";
    private static final String ACUMULADO = "consumo_acumulado_g";
    private static final List<String> COLUNAS =
            List.of(SEMANA, ESPERADO, MINIMO, MAXIMO, ENERGIA, CONSUMO, ACUMULADO);

    private static final Pattern INTEIRO = Pattern.compile("\\d{1,6}");
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final BigDecimal LIMITE = new BigDecimal("1000000"); // o banco é NUMERIC(8,2)

    private StandardCsvParser() {
    }

    public static List<MetricaCsv> ler(InputStream csv) {
        List<String> linhas = linhas(csv);
        if (linhas.isEmpty() || linhas.getFirst().isBlank()) {
            throw erro(1, "arquivo vazio ou sem cabeçalho");
        }
        String separador = linhas.getFirst().contains(";") ? ";" : ",";
        List<String> cabecalho = cabecalho(linhas.getFirst(), separador);

        Map<Integer, MetricaCsv> porSemana = new TreeMap<>();
        Map<Integer, Integer> linhaDaSemana = new TreeMap<>();
        for (int i = 1; i < linhas.size(); i++) {
            int numero = i + 1;
            List<String> celulas = celulas(linhas.get(i), separador);
            if (celulas.stream().allMatch(String::isEmpty)) {
                continue;
            }
            // contagem diferente indica coluna deslocada, como "360,5" num CSV separado por vírgula
            if (celulas.size() != cabecalho.size()) {
                throw erro(numero, "esperadas " + cabecalho.size() + " colunas, encontradas " + celulas.size());
            }
            MetricaCsv metrica = new Linha(numero, separador, cabecalho, celulas).metrica();
            if (porSemana.put(metrica.semana(), metrica) != null) {
                throw erro(numero, "semana duplicada (" + metrica.semana() + ")");
            }
            linhaDaSemana.put(metrica.semana(), numero);
        }

        if (porSemana.isEmpty()) {
            throw erro(1, "o arquivo não tem linhas de dados");
        }
        int esperada = 1;
        for (int semana : porSemana.keySet()) {
            if (semana != esperada) {
                throw erro(linhaDaSemana.get(semana),
                        "falta a semana " + esperada + " (encontrada a semana " + semana + ")");
            }
            esperada++;
        }
        return List.copyOf(porSemana.values());
    }

    private static List<String> linhas(InputStream csv) {
        try {
            String texto = new String(csv.readAllBytes(), StandardCharsets.UTF_8);
            if (texto.startsWith("\uFEFF")) {
                texto = texto.substring(1);
            }
            return texto.lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> cabecalho(String linha, String separador) {
        List<String> nomes = new ArrayList<>();
        for (String celula : celulas(linha, separador)) {
            if (celula.isEmpty()) {
                throw erro(1, "cabeçalho com coluna vazia (separador sobrando no fim?)");
            }
            String nome = celula.toLowerCase(Locale.ROOT);
            if (!COLUNAS.contains(nome)) {
                throw erro(1, "coluna desconhecida (" + celula + ")");
            }
            if (nomes.contains(nome)) {
                throw erro(1, "coluna repetida (" + nome + ")");
            }
            nomes.add(nome);
        }
        for (String obrigatoria : List.of(SEMANA, ESPERADO)) {
            if (!nomes.contains(obrigatoria)) {
                throw erro(1, "coluna obrigatória ausente (" + obrigatoria + ")");
            }
        }
        return nomes;
    }

    private static List<String> celulas(String linha, String separador) {
        return Arrays.stream(linha.split(separador, -1)).map(StandardCsvParser::limpar).toList();
    }

    private static String limpar(String celula) {
        String limpa = celula.strip();
        if (limpa.length() >= 2 && limpa.startsWith("\"") && limpa.endsWith("\"")) {
            limpa = limpa.substring(1, limpa.length() - 1).strip();
        }
        return limpa;
    }

    private static CsvInvalidoException erro(int linha, String mensagem) {
        return new CsvInvalidoException("Linha " + linha + ": " + mensagem);
    }

    /** Uma linha de dados já separada em células, com a validação de cada campo. */
    private record Linha(int numero, String separador, List<String> cabecalho, List<String> celulas) {

        MetricaCsv metrica() {
            int semana = semana();
            BigDecimal esperado = positivo(ESPERADO, decimal(ESPERADO));
            if (esperado == null) {
                throw erro(numero, ESPERADO + " é obrigatório");
            }
            BigDecimal minimo = positivo(MINIMO, decimal(MINIMO));
            BigDecimal maximo = decimal(MAXIMO);
            if ((minimo == null) != (maximo == null)) {
                throw erro(numero, "preencha " + MINIMO + " e " + MAXIMO + " juntos, ou nenhum dos dois");
            }
            if (minimo != null && (minimo.compareTo(esperado) > 0 || esperado.compareTo(maximo) > 0)) {
                throw erro(numero, ESPERADO + " está fora da faixa entre " + MINIMO + " e " + MAXIMO);
            }
            return new MetricaCsv(semana, esperado, minimo, maximo,
                    naoNegativo(ENERGIA), naoNegativo(CONSUMO), naoNegativo(ACUMULADO));
        }

        private int semana() {
            String texto = texto(SEMANA);
            if (!INTEIRO.matcher(texto).matches() || Integer.parseInt(texto) < 1) {
                throw erro(numero, SEMANA + " deve ser um número inteiro a partir de 1 (" + texto + ")");
            }
            if (Integer.parseInt(texto) > MAX_SEMANAS) {
                throw erro(numero, SEMANA + " acima do máximo de " + MAX_SEMANAS + " (" + texto + ")");
            }
            return Integer.parseInt(texto);
        }

        private String texto(String coluna) {
            int indice = cabecalho.indexOf(coluna);
            return indice < 0 ? "" : celulas.get(indice);
        }

        private BigDecimal decimal(String coluna) {
            String texto = texto(coluna);
            if (texto.isEmpty()) {
                return null;
            }
            String normalizado = separador.equals(";") ? texto.replace(',', '.') : texto;
            if (!DECIMAL.matcher(normalizado).matches()) {
                throw erro(numero, coluna + " não é um número válido (" + texto + ")");
            }
            BigDecimal valor = new BigDecimal(normalizado);
            if (valor.scale() > 2) {
                throw erro(numero, coluna + " aceita no máximo 2 casas decimais (" + texto + ")");
            }
            if (valor.compareTo(LIMITE) >= 0) {
                throw erro(numero, coluna + " deve ser menor que 1000000 (" + texto + ")");
            }
            return valor;
        }

        private BigDecimal positivo(String coluna, BigDecimal valor) {
            if (valor != null && valor.signum() <= 0) {
                throw erro(numero, coluna + " deve ser maior que zero");
            }
            return valor;
        }

        private BigDecimal naoNegativo(String coluna) {
            BigDecimal valor = decimal(coluna);
            if (valor != null && valor.signum() < 0) {
                throw erro(numero, coluna + " não pode ser negativo");
            }
            return valor;
        }
    }
}
