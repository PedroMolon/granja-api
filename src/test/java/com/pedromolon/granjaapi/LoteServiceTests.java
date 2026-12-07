package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.standard.Standard;
import com.pedromolon.granjaapi.standard.StandardRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sem @Transactional na classe: o teste confere o commit real e por isso limpa as tabelas. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LoteServiceTests {

    private static final LocalDate ALOJAMENTO = LocalDate.of(2026, 1, 5);

    @Autowired
    private LoteService service;

    @Autowired
    private EmpresaRepository empresas;

    @Autowired
    private StandardRepository standards;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    private Long standardId;

    @BeforeEach
    void prepararBanco() {
        limparBanco();
        var empresa = new Empresa();
        empresa.setNome("Lohmann");
        var standard = new Standard();
        standard.setEmpresa(empresas.save(empresa));
        standard.setNome("Brown-Lite");
        standardId = standards.save(standard).getId();
    }

    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void relogioUsaOFusoDeSaoPaulo() {
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("America/Sao_Paulo"));
    }

    @Test
    void criaLoteAtivoComTodosOsCampos() {
        var lote = service.criar(new LoteRequest(standardId, "L-01", ALOJAMENTO, 1000, "G1", "Granja X"));

        assertThat(lote.id()).isNotNull();
        assertThat(lote).isEqualTo(new LoteResponse(lote.id(), standardId, "Brown-Lite", "L-01", ALOJAMENTO, 1000,
                StatusLote.ATIVO, null, "G1", "Granja X"));
        assertThat(service.buscar(lote.id())).isEqualTo(lote);
    }

    @Test
    void gravaOCodigoSemEspacosNasPontas() {
        var lote = service.criar(comCodigo("\tL-01\n"));

        assertThat(jdbc.queryForObject("SELECT codigo FROM tb_lote WHERE id = ?", String.class, lote.id()))
                .isEqualTo("L-01");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\t\n"})
    void rejeitaCodigoEmBranco(String codigo) {
        assertRegra(comCodigo(codigo), "O código do lote é obrigatório");
    }

    @ParameterizedTest
    @ValueSource(strings = {"L\t01", "L\n01", "L\r\n01"})
    void rejeitaCodigoComCaractereDeControle(String codigo) {
        assertRegra(comCodigo(codigo), "O código do lote não pode conter quebras de linha nem tabulação");
    }

    @Test
    void aceitaCodigoCom60Caracteres() {
        assertThat(service.criar(comCodigo("a".repeat(60))).codigo()).hasSize(60);
    }

    @Test
    void rejeitaCodigoCom61Caracteres() {
        assertRegra(comCodigo("a".repeat(61)), "O código do lote deve ter no máximo 60 caracteres");
    }

    @Test
    void rejeitaCodigoDuplicadoComCaixaDiferente() {
        service.criar(comCodigo("L-01"));

        assertThatThrownBy(() -> service.criar(comCodigo(" l-01 ")))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe um lote com esse código");
        assertThat(service.listar(null)).hasSize(1);
    }

    @Test
    void rejeitaCodigoDeLoteJaFinalizado() {
        finalizar(service.criar(comCodigo("L-01")).id());

        assertThatThrownBy(() -> service.criar(comCodigo("l-01")))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe um lote com esse código");
    }

    @Test
    void rejeitaStandardNulo() {
        assertRegra(new LoteRequest(null, "L-01", ALOJAMENTO, 1000, null, null),
                "O standard do lote é obrigatório");
    }

    @Test
    void standardInexistente() {
        assertThatThrownBy(() -> service.criar(
                new LoteRequest(standardId + 999, "L-01", ALOJAMENTO, 1000, null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Standard não encontrado");
    }

    @Test
    void rejeitaAlojamentoNulo() {
        assertRegra(new LoteRequest(standardId, "L-01", null, 1000, null, null),
                "A data de alojamento é obrigatória");
    }

    @Test
    void rejeitaAlojamentoFuturo() {
        var amanha = LocalDate.now(clock).plusDays(1);

        assertRegra(new LoteRequest(standardId, "L-01", amanha, 1000, null, null),
                "A data de alojamento não pode ser futura");
    }

    @Test
    void aceitaAlojamentoHoje() {
        var hoje = LocalDate.now(clock);

        assertThat(service.criar(new LoteRequest(standardId, "L-01", hoje, 1000, null, null)).dataAlojamento())
                .isEqualTo(hoje);
    }

    @Test
    void rejeitaQuantidadeNula() {
        assertRegra(new LoteRequest(standardId, "L-01", ALOJAMENTO, null, null, null),
                "A quantidade inicial é obrigatória");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejeitaQuantidadeMenorQueUm(int quantidade) {
        assertRegra(new LoteRequest(standardId, "L-01", ALOJAMENTO, quantidade, null, null),
                "A quantidade inicial deve ser maior que zero");
    }

    @Test
    void aceitaQuantidadeUm() {
        assertThat(service.criar(new LoteRequest(standardId, "L-01", ALOJAMENTO, 1, null, null)).quantidadeInicial())
                .isOne();
    }

    @Test
    void removeEspacosDeGalpaoEOrigem() {
        var lote = service.criar(comLocal("  G1  ", "\tGranja X\n"));

        assertThat(lote.galpao()).isEqualTo("G1");
        assertThat(lote.origem()).isEqualTo("Granja X");
    }

    @Test
    void galpaoEOrigemEmBrancoViramNulos() {
        var lote = service.criar(comLocal("   ", ""));

        assertThat(lote.galpao()).isNull();
        assertThat(lote.origem()).isNull();
    }

    @Test
    void aceitaGalpaoEOrigemNoLimite() {
        var lote = service.criar(comLocal("a".repeat(60), "b".repeat(120)));

        assertThat(lote.galpao()).hasSize(60);
        assertThat(lote.origem()).hasSize(120);
    }

    @Test
    void rejeitaGalpaoAcimaDoLimite() {
        assertRegra(comLocal("a".repeat(61), null), "O galpão deve ter no máximo 60 caracteres");
    }

    @Test
    void rejeitaOrigemAcimaDoLimite() {
        assertRegra(comLocal(null, "b".repeat(121)), "A origem deve ter no máximo 120 caracteres");
    }

    @Test
    void listaPorAlojamentoDecrescenteEFiltraPorStatus() {
        criarEm("ANTIGO", ALOJAMENTO);
        var meio = criarEm("MEIO", ALOJAMENTO.plusDays(1));
        criarEm("NOVO", ALOJAMENTO.plusDays(2));
        finalizar(meio.id());

        assertThat(service.listar(null)).extracting(LoteResponse::codigo).containsExactly("NOVO", "MEIO", "ANTIGO");
        assertThat(service.listar(StatusLote.ATIVO)).extracting(LoteResponse::codigo)
                .containsExactly("NOVO", "ANTIGO");
        assertThat(service.listar(StatusLote.FINALIZADO)).extracting(LoteResponse::codigo).containsExactly("MEIO");
    }

    @Test
    void buscarInexistente() {
        assertThatThrownBy(() -> service.buscar(999L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Lote não encontrado");
    }

    private LoteRequest comCodigo(String codigo) {
        return new LoteRequest(standardId, codigo, ALOJAMENTO, 1000, null, null);
    }

    private LoteRequest comLocal(String galpao, String origem) {
        return new LoteRequest(standardId, "L-01", ALOJAMENTO, 1000, galpao, origem);
    }

    private LoteResponse criarEm(String codigo, LocalDate alojamento) {
        return service.criar(new LoteRequest(standardId, codigo, alojamento, 1000, null, null));
    }

    private void finalizar(Long loteId) {
        jdbc.update("UPDATE tb_lote SET status = 'FINALIZADO', data_finalizacao = data_alojamento WHERE id = ?",
                loteId);
    }

    private void assertRegra(LoteRequest request, String mensagem) {
        assertThatThrownBy(() -> service.criar(request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
        assertThat(service.listar(null)).isEmpty();
    }
}
