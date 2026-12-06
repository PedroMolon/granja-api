package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.standard.importacao.CsvInvalidoException;
import com.pedromolon.granjaapi.standard.importacao.StandardImportacaoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Sem @Transactional na classe: o service abre a própria transação e o teste confere o commit real.
 * Por isso cada teste começa limpando as tabelas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StandardImportacaoServiceTests {

    private static final String CSV_MINIMO = "semana,peso_esperado_g\n1,75\n2,125\n";

    @Autowired
    private StandardImportacaoService service;

    @Autowired
    private EmpresaRepository empresas;

    @Autowired
    private JdbcTemplate jdbc;

    private Long empresaId;

    @BeforeEach
    void prepararBanco() {
        limparTabelas();
        empresaId = criarEmpresa("Lohmann");
    }

    /** Os dados são commitados de verdade; sem limpar no fim, quebrariam testes de outras classes. */
    @AfterEach
    void limparTabelas() {
        // ordem das FKs: filhas antes das mães
        jdbc.execute("DELETE FROM tb_mortalidade");
        jdbc.execute("DELETE FROM tb_pesagem");
        jdbc.execute("DELETE FROM tb_lote");
        jdbc.execute("DELETE FROM tb_metrica");
        jdbc.execute("DELETE FROM tb_standard");
        jdbc.execute("DELETE FROM tb_empresa");
    }

    @Test
    void criaStandardComAsMetricasDaFixtureLohmann() throws IOException {
        var resultado = service.importar(empresaId, "Brown-Lite", new BigDecimal("5"), fixtureLohmann());

        assertThat(resultado.criado()).isTrue();
        assertThat(resultado.semanas()).isEqualTo(95);
        assertThat(resultado.nome()).isEqualTo("Brown-Lite");
        assertThat(metricas(resultado.standardId())).hasSize(95);

        var semana5 = metricas(resultado.standardId()).get(4);
        assertThat(semana5.get("semana")).isEqualTo(5);
        assertThat(semana5.get("peso_esperado_g")).isEqualTo(new BigDecimal("360.00"));
        assertThat(semana5.get("peso_min_g")).isEqualTo(new BigDecimal("347.00"));
        assertThat(semana5.get("peso_max_g")).isEqualTo(new BigDecimal("373.00"));
        assertThat(semana5.get("energia_kj_ave_dia")).isEqualTo(new BigDecimal("399.00"));
        assertThat(semana5.get("consumo_g_ave_dia")).isEqualTo(new BigDecimal("35.00"));
        assertThat(semana5.get("consumo_acumulado_g")).isEqualTo(new BigDecimal("791.00"));
        assertThat(tolerancia(resultado.standardId())).isEqualByComparingTo("5");
    }

    @Test
    void reimportarSubstituiTodasAsMetricasEAtualizaATolerancia() throws IOException {
        var primeira = service.importar(empresaId, "Brown-Lite", new BigDecimal("5"), fixtureLohmann());

        var segunda = service.importar(empresaId, "Brown-Lite", new BigDecimal("7.5"),
                csv("semana,peso_esperado_g\n1,80\n2,130\n"));

        assertThat(segunda.standardId()).isEqualTo(primeira.standardId());
        assertThat(segunda.criado()).isFalse();
        assertThat(segunda.semanas()).isEqualTo(2);
        var metricas = metricas(segunda.standardId());
        assertThat(metricas).extracting(m -> m.get("semana")).containsExactly(1, 2);
        assertThat(metricas).extracting(m -> m.get("peso_esperado_g"))
                .containsExactly(new BigDecimal("80.00"), new BigDecimal("130.00"));
        assertThat(metricas).extracting(m -> m.get("energia_kj_ave_dia")).containsOnlyNulls();
        assertThat(contar("tb_metrica")).isEqualTo(2);
        assertThat(contar("tb_standard")).isEqualTo(1);
        assertThat(tolerancia(segunda.standardId())).isEqualByComparingTo("7.5");
    }

    @Test
    void reimportarSemToleranciaVoltaParaNula() {
        var primeira = service.importar(empresaId, "Brown-Lite", new BigDecimal("5"), csv(CSV_MINIMO));

        service.importar(empresaId, "Brown-Lite", null, csv(CSV_MINIMO));

        assertThat(tolerancia(primeira.standardId())).isNull();
    }

    @Test
    void nomeComCaixaDiferenteReaproveitaOStandardEMantemONomeOriginal() {
        var primeira = service.importar(empresaId, "Brown-Lite", null, csv(CSV_MINIMO));

        var segunda = service.importar(empresaId, "  BROWN-lite ", null, csv(CSV_MINIMO));

        assertThat(segunda.standardId()).isEqualTo(primeira.standardId());
        assertThat(segunda.criado()).isFalse();
        assertThat(segunda.nome()).isEqualTo("Brown-Lite");
        assertThat(nomeGravado(primeira.standardId())).isEqualTo("Brown-Lite");
        assertThat(contar("tb_standard")).isEqualTo(1);
    }

    @Test
    void csvInvalidoNoReimportNaoAlteraNada() throws IOException {
        var primeira = service.importar(empresaId, "Brown-Lite", new BigDecimal("5"), fixtureLohmann());

        assertThatThrownBy(() -> service.importar(empresaId, "Brown-Lite", new BigDecimal("9"),
                csv("semana,peso_esperado_g\n1,80\n3,200\n")))
                .isInstanceOf(CsvInvalidoException.class);

        assertThat(metricas(primeira.standardId())).hasSize(95);
        assertThat(metricas(primeira.standardId()).get(4).get("peso_esperado_g"))
                .isEqualTo(new BigDecimal("360.00"));
        assertThat(tolerancia(primeira.standardId())).isEqualByComparingTo("5");
    }

    @Test
    void csvInvalidoNaoCriaStandard() {
        assertThatThrownBy(() -> service.importar(empresaId, "Novo", null, csv("semana\n1\n")))
                .isInstanceOf(CsvInvalidoException.class);

        assertThat(contar("tb_standard")).isZero();
    }

    @Test
    void empresaInexistente() {
        assertThatThrownBy(() -> service.importar(empresaId + 999, "Brown-Lite", null, csv(CSV_MINIMO)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Empresa não encontrada");

        assertThat(contar("tb_standard")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t\n"})
    void rejeitaNomeEmBranco(String nome) {
        assertThatThrownBy(() -> service.importar(empresaId, nome, null, csv(CSV_MINIMO)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void rejeitaNomeNulo() {
        assertThatThrownBy(() -> service.importar(empresaId, null, null, csv(CSV_MINIMO)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void rejeitaNomeComMaisDe120Caracteres() {
        assertThatThrownBy(() -> service.importar(empresaId, "a".repeat(121), null, csv(CSV_MINIMO)))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(contar("tb_standard")).isZero();
    }

    @Test
    void aceitaNomeComExatamente120Caracteres() {
        var resultado = service.importar(empresaId, "a".repeat(120), null, csv(CSV_MINIMO));

        assertThat(resultado.nome()).hasSize(120);
    }

    @Test
    void gravaONomeSemEspacosNasPontas() {
        var resultado = service.importar(empresaId, "  Brown-Lite \t", null, csv(CSV_MINIMO));

        assertThat(resultado.nome()).isEqualTo("Brown-Lite");
        assertThat(nomeGravado(resultado.standardId())).isEqualTo("Brown-Lite");
    }

    @Test
    void validaONomeAntesDeLerOCsv() {
        assertThatThrownBy(() -> service.importar(empresaId, " ", null, csv("")))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "100.01", "5.123"})
    void rejeitaToleranciaInvalida(String tolerancia) {
        assertThatThrownBy(() -> service.importar(empresaId, "Brown-Lite", new BigDecimal(tolerancia),
                csv(CSV_MINIMO)))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(contar("tb_standard")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "100", "5", "5.10", "5.100"})
    void aceitaToleranciaValida(String tolerancia) {
        var resultado = service.importar(empresaId, "Brown-Lite", new BigDecimal(tolerancia), csv(CSV_MINIMO));

        assertThat(tolerancia(resultado.standardId())).isEqualByComparingTo(tolerancia);
    }

    @Test
    void aceitaToleranciaNula() {
        var resultado = service.importar(empresaId, "Brown-Lite", null, csv(CSV_MINIMO));

        assertThat(tolerancia(resultado.standardId())).isNull();
    }

    @Test
    void mesmoNomeEmDuasEmpresasGeraStandardsIndependentes() {
        Long outraEmpresa = criarEmpresa("Hy-Line");
        var a = service.importar(empresaId, "Brown-Lite", new BigDecimal("5"), csv(CSV_MINIMO));

        var b = service.importar(outraEmpresa, "Brown-Lite", new BigDecimal("8"),
                csv("semana,peso_esperado_g\n1,90\n"));

        assertThat(b.standardId()).isNotEqualTo(a.standardId());
        assertThat(a.criado()).isTrue();
        assertThat(b.criado()).isTrue();
        assertThat(metricas(a.standardId())).hasSize(2);
        assertThat(metricas(b.standardId())).hasSize(1);
        assertThat(tolerancia(a.standardId())).isEqualByComparingTo("5");
        assertThat(tolerancia(b.standardId())).isEqualByComparingTo("8");
    }

    private Long criarEmpresa(String nome) {
        var empresa = new Empresa();
        empresa.setNome(nome);
        return empresas.save(empresa).getId();
    }

    private static InputStream csv(String conteudo) {
        return new ByteArrayInputStream(conteudo.getBytes(StandardCharsets.UTF_8));
    }

    private static InputStream fixtureLohmann() throws IOException {
        InputStream stream = StandardImportacaoServiceTests.class.getResourceAsStream("/standards/lohmann_brown_lite.csv");
        assertThat(stream).as("fixture lohmann_brown_lite.csv").isNotNull();
        return stream;
    }

    private List<Map<String, Object>> metricas(Long standardId) {
        return jdbc.queryForList("SELECT * FROM tb_metrica WHERE standard_id = ? ORDER BY semana", standardId);
    }

    private BigDecimal tolerancia(Long standardId) {
        return jdbc.queryForObject("SELECT tolerancia_percentual FROM tb_standard WHERE id = ?",
                BigDecimal.class, standardId);
    }

    private String nomeGravado(Long standardId) {
        return jdbc.queryForObject("SELECT nome FROM tb_standard WHERE id = ?", String.class, standardId);
    }

    private int contar(String tabela) {
        return jdbc.queryForObject("SELECT count(*) FROM " + tabela, Integer.class);
    }
}
