package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.lote.Lote;
import com.pedromolon.granjaapi.lote.LoteRepository;
import com.pedromolon.granjaapi.pesagem.PesagemRequest;
import com.pedromolon.granjaapi.pesagem.PesagemResponse;
import com.pedromolon.granjaapi.pesagem.PesagemService;
import com.pedromolon.granjaapi.standard.Standard;
import com.pedromolon.granjaapi.standard.StandardRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sem @Transactional na classe: o teste confere o commit real e por isso limpa as tabelas. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PesagemServiceTests {

    private static final LocalDate ALOJAMENTO = LocalDate.of(2026, 1, 5);
    private static final LocalDate DATA = ALOJAMENTO.plusDays(7);
    private static final int QUANTIDADE = 1000;

    @Autowired
    private PesagemService service;

    @Autowired
    private EmpresaRepository empresas;

    @Autowired
    private StandardRepository standards;

    @Autowired
    private LoteRepository lotes;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    private Standard standard;
    private Long loteId;

    @BeforeEach
    void prepararBanco() {
        limparBanco();
        var empresa = new Empresa();
        empresa.setNome("Lohmann");
        var novo = new Standard();
        novo.setEmpresa(empresas.save(empresa));
        novo.setNome("Brown-Lite");
        standard = standards.save(novo);
        loteId = criarLote("L-01");
    }

    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void criaComTodosOsCampos() {
        var criada = service.criar(loteId, new PesagemRequest(DATA, new BigDecimal("125.25"), 50, "amostra do G1"));

        assertThat(criada).isEqualTo(new PesagemResponse(criada.id(), loteId, DATA, new BigDecimal("125.25"), 50,
                "amostra do G1"));
        var linha = jdbc.queryForMap("SELECT * FROM tb_pesagem WHERE id = ?", criada.id());
        assertThat(linha)
                .containsEntry("lote_id", loteId)
                .containsEntry("data", java.sql.Date.valueOf(DATA))
                .containsEntry("peso_medio_g", new BigDecimal("125.25"))
                .containsEntry("tamanho_amostra", 50)
                .containsEntry("observacao", "amostra do G1");
    }

    @Test
    void guardaOPesoComDuasCasas() {
        var criada = service.criar(loteId, comPeso("1850.5"));

        assertThat(criada.pesoMedioG()).isEqualTo(new BigDecimal("1850.50"));
        assertThat(jdbc.queryForObject("SELECT peso_medio_g FROM tb_pesagem", BigDecimal.class))
                .isEqualTo(new BigDecimal("1850.50"));
    }

    @Test
    void aceitaSemAmostraESemObservacao() {
        var criada = service.criar(loteId, comPeso("100"));

        assertThat(criada.tamanhoAmostra()).isNull();
        assertThat(criada.observacao()).isNull();
    }

    @Test
    void aceitaDataDoAlojamento() {
        assertThat(service.criar(loteId, comData(ALOJAMENTO)).data()).isEqualTo(ALOJAMENTO);
    }

    @Test
    void rejeitaDataAnteriorAoAlojamento() {
        assertRegra(comData(ALOJAMENTO.minusDays(1)), "A data da pesagem não pode ser anterior ao alojamento");
    }

    @Test
    void aceitaHoje() {
        var hoje = LocalDate.now(clock);

        assertThat(service.criar(loteId, comData(hoje)).data()).isEqualTo(hoje);
    }

    @Test
    void rejeitaDataFutura() {
        assertRegra(comData(LocalDate.now(clock).plusDays(1)), "A data da pesagem não pode ser futura");
    }

    @Test
    void rejeitaDataNula() {
        assertRegra(comData(null), "A data da pesagem é obrigatória");
    }

    @Test
    void rejeitaPesoNulo() {
        assertRegra(new PesagemRequest(DATA, null, null, null), "O peso médio é obrigatório");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    void rejeitaPesoNaoPositivo(String peso) {
        assertRegra(comPeso(peso), "O peso médio deve ser maior que zero");
    }

    @Test
    void rejeitaPesoComTresCasas() {
        assertRegra(comPeso("10.123"), "O peso médio deve ter no máximo 2 casas decimais");
    }

    @Test
    void aceitaZerosSobrandoNasCasas() {
        assertThat(service.criar(loteId, comPeso("10.100")).pesoMedioG()).isEqualTo(new BigDecimal("10.10"));
    }

    @Test
    void aceitaOMaiorPeso() {
        assertThat(service.criar(loteId, comPeso("999999.99")).pesoMedioG())
                .isEqualTo(new BigDecimal("999999.99"));
    }

    @Test
    void rejeitaPesoDeUmMilhao() {
        assertRegra(comPeso("1000000"), "O peso médio deve ser menor que 1.000.000 g");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejeitaAmostraMenorQueUm(int amostra) {
        assertRegra(comAmostra(amostra), "O tamanho da amostra deve ser maior que zero");
    }

    @Test
    void aceitaAmostraIgualAQuantidadeInicial() {
        assertThat(service.criar(loteId, comAmostra(QUANTIDADE)).tamanhoAmostra()).isEqualTo(QUANTIDADE);
    }

    @Test
    void rejeitaAmostraAcimaDaQuantidadeInicial() {
        assertRegra(comAmostra(QUANTIDADE + 1), "O tamanho da amostra não pode passar da quantidade inicial do lote");
    }

    @Test
    void observacaoEmBrancoViraNula() {
        assertThat(service.criar(loteId, comObservacao("  \n ")).observacao()).isNull();
    }

    @Test
    void aparaAObservacao() {
        assertThat(service.criar(loteId, comObservacao("  ok \n")).observacao()).isEqualTo("ok");
    }

    @Test
    void aceitaObservacaoCom500Caracteres() {
        assertThat(service.criar(loteId, comObservacao("a".repeat(500))).observacao()).hasSize(500);
    }

    @Test
    void rejeitaObservacaoCom501Caracteres() {
        assertRegra(comObservacao("a".repeat(501)), "A observação deve ter no máximo 500 caracteres");
    }

    @Test
    void aceitaDuasPesagensNaMesmaData() {
        service.criar(loteId, comPeso("100"));
        service.criar(loteId, comPeso("110"));

        assertThat(service.listar(loteId)).hasSize(2);
    }

    @Test
    void criarEmLoteInexistente() {
        assertNaoEncontrado(() -> service.criar(999L, comPeso("100")), "Lote não encontrado");
    }

    @Test
    void loteFinalizadoNaoAceitaPesagem() {
        finalizar(loteId);

        assertRegra(comPeso("100"), "O lote está finalizado e não aceita novas pesagens");
    }

    @Test
    void listaPorDataEId() {
        var terceira = service.criar(loteId, comData(DATA.plusDays(1)));
        var primeira = service.criar(loteId, comData(DATA));
        var segunda = service.criar(loteId, comData(DATA));

        assertThat(service.listar(loteId)).extracting(PesagemResponse::id)
                .containsExactly(primeira.id(), segunda.id(), terceira.id());
    }

    @Test
    void listarLoteInexistente() {
        assertNaoEncontrado(() -> service.listar(999L), "Lote não encontrado");
    }

    @Test
    void excluiPesagem() {
        var criada = service.criar(loteId, comPeso("100"));

        service.excluir(loteId, criada.id());

        assertThat(total()).isZero();
    }

    @Test
    void excluirEmLoteInexistente() {
        assertNaoEncontrado(() -> service.excluir(999L, 1L), "Lote não encontrado");
    }

    @Test
    void loteFinalizadoNaoPermiteExcluir() {
        var criada = service.criar(loteId, comPeso("100"));
        finalizar(loteId);

        assertThatThrownBy(() -> service.excluir(loteId, criada.id()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O lote está finalizado e não permite excluir pesagens");
        assertThat(total()).isOne();
    }

    @Test
    void excluirPesagemInexistente() {
        assertNaoEncontrado(() -> service.excluir(loteId, 999L), "Pesagem não encontrada");
    }

    @Test
    void naoExcluiPesagemDeOutroLote() {
        Long outroLote = criarLote("L-02");
        var doOutro = service.criar(outroLote, comPeso("100"));

        assertNaoEncontrado(() -> service.excluir(loteId, doOutro.id()), "Pesagem não encontrada");
        assertThat(total()).isOne();
    }

    private Long criarLote(String codigo) {
        var lote = new Lote();
        lote.setStandard(standard);
        lote.setCodigo(codigo);
        lote.setDataAlojamento(ALOJAMENTO);
        lote.setQuantidadeInicial(QUANTIDADE);
        return lotes.save(lote).getId();
    }

    private void finalizar(Long id) {
        jdbc.update("UPDATE tb_lote SET status = 'FINALIZADO', data_finalizacao = ? WHERE id = ?",
                DATA.plusDays(30), id);
    }

    private static PesagemRequest comData(LocalDate data) {
        return new PesagemRequest(data, new BigDecimal("100"), null, null);
    }

    private static PesagemRequest comPeso(String peso) {
        return new PesagemRequest(DATA, new BigDecimal(peso), null, null);
    }

    private static PesagemRequest comAmostra(Integer amostra) {
        return new PesagemRequest(DATA, new BigDecimal("100"), amostra, null);
    }

    private static PesagemRequest comObservacao(String observacao) {
        return new PesagemRequest(DATA, new BigDecimal("100"), null, observacao);
    }

    private void assertRegra(PesagemRequest request, String mensagem) {
        assertThatThrownBy(() -> service.criar(loteId, request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
        assertThat(total()).isZero();
    }

    private void assertNaoEncontrado(Runnable acao, String mensagem) {
        assertThatThrownBy(acao::run)
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage(mensagem);
    }

    private Integer total() {
        return jdbc.queryForObject("SELECT count(*) FROM tb_pesagem", Integer.class);
    }
}
