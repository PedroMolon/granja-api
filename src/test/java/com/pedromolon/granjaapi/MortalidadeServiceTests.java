package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.lote.Lote;
import com.pedromolon.granjaapi.lote.LoteRepository;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRequest;
import com.pedromolon.granjaapi.mortalidade.MortalidadeResponse;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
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

import java.time.Clock;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sem @Transactional na classe: o teste confere o commit real e por isso limpa as tabelas. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MortalidadeServiceTests {

    private static final LocalDate ALOJAMENTO = LocalDate.of(2026, 1, 5);
    private static final LocalDate DATA = ALOJAMENTO.plusDays(7);
    private static final int QUANTIDADE = 1000;
    private static final String ACUMULADO =
            "A mortalidade acumulada não pode passar da quantidade inicial do lote";

    @Autowired
    private MortalidadeService service;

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
        var criado = service.criar(loteId, new MortalidadeRequest(DATA, 12, "calor"));

        assertThat(criado).isEqualTo(new MortalidadeResponse(criado.id(), loteId, DATA, 12, "calor"));
        assertThat(jdbc.queryForMap("SELECT * FROM tb_mortalidade WHERE id = ?", criado.id()))
                .containsEntry("lote_id", loteId)
                .containsEntry("data", java.sql.Date.valueOf(DATA))
                .containsEntry("quantidade", 12)
                .containsEntry("motivo", "calor");
    }

    @Test
    void aceitaSemMotivo() {
        assertThat(service.criar(loteId, comQuantidade(1)).motivo()).isNull();
    }

    @Test
    void aceitaDataDoAlojamento() {
        assertThat(service.criar(loteId, comData(ALOJAMENTO)).data()).isEqualTo(ALOJAMENTO);
    }

    @Test
    void rejeitaDataAnteriorAoAlojamento() {
        assertRegra(comData(ALOJAMENTO.minusDays(1)), "A data da mortalidade não pode ser anterior ao alojamento");
    }

    @Test
    void aceitaHoje() {
        var hoje = LocalDate.now(clock);

        assertThat(service.criar(loteId, comData(hoje)).data()).isEqualTo(hoje);
    }

    @Test
    void rejeitaDataFutura() {
        assertRegra(comData(LocalDate.now(clock).plusDays(1)), "A data da mortalidade não pode ser futura");
    }

    @Test
    void rejeitaDataNula() {
        assertRegra(comData(null), "A data da mortalidade é obrigatória");
    }

    @Test
    void rejeitaQuantidadeNula() {
        assertRegra(comQuantidade(null), "A quantidade de aves mortas é obrigatória");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejeitaQuantidadeMenorQueUm(int quantidade) {
        assertRegra(comQuantidade(quantidade), "A quantidade de aves mortas deve ser maior que zero");
    }

    @Test
    void acumuladoPodeIgualarAQuantidadeInicial() {
        service.criar(loteId, comQuantidade(600));
        service.criar(loteId, comQuantidade(400));

        assertThat(soma()).isEqualTo(QUANTIDADE);
    }

    @Test
    void acumuladoNaoPassaDaQuantidadeInicial() {
        service.criar(loteId, comQuantidade(600));

        assertThatThrownBy(() -> service.criar(loteId, comQuantidade(401)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(ACUMULADO);
        assertThat(total()).isOne();
        assertThat(soma()).isEqualTo(600);
    }

    @Test
    void rejeitaQuantidadeAcimaDaInicialDeUmaVez() {
        assertRegra(comQuantidade(QUANTIDADE + 1), ACUMULADO);
    }

    @Test
    void rejeitaQuantidadeQueEstourariaUmInt() {
        service.criar(loteId, comQuantidade(1));

        assertThatThrownBy(() -> service.criar(loteId, comQuantidade(Integer.MAX_VALUE)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(ACUMULADO);
    }

    @Test
    void acumuladoDeOutroLoteNaoConta() {
        service.criar(criarLote("L-02"), comQuantidade(QUANTIDADE));

        assertThat(service.criar(loteId, comQuantidade(QUANTIDADE)).quantidade()).isEqualTo(QUANTIDADE);
    }

    @Test
    void excluirLiberaEspacoNoAcumulado() {
        var criado = service.criar(loteId, comQuantidade(QUANTIDADE));

        service.excluir(loteId, criado.id());
        service.criar(loteId, comQuantidade(QUANTIDADE));

        assertThat(soma()).isEqualTo(QUANTIDADE);
    }

    @Test
    void motivoEmBrancoViraNulo() {
        assertThat(service.criar(loteId, comMotivo("  \n ")).motivo()).isNull();
    }

    @Test
    void aparaOMotivo() {
        assertThat(service.criar(loteId, comMotivo("  calor \n")).motivo()).isEqualTo("calor");
    }

    @Test
    void aceitaMotivoCom160Caracteres() {
        assertThat(service.criar(loteId, comMotivo("a".repeat(160))).motivo()).hasSize(160);
    }

    @Test
    void rejeitaMotivoCom161Caracteres() {
        assertRegra(comMotivo("a".repeat(161)), "O motivo deve ter no máximo 160 caracteres");
    }

    @Test
    void aceitaDoisRegistrosNaMesmaData() {
        service.criar(loteId, comQuantidade(1));
        service.criar(loteId, comQuantidade(2));

        assertThat(service.listar(loteId)).hasSize(2);
    }

    @Test
    void criarEmLoteInexistente() {
        assertNaoEncontrado(() -> service.criar(999L, comQuantidade(1)), "Lote não encontrado");
    }

    @Test
    void loteFinalizadoNaoAceitaRegistro() {
        finalizar(loteId);

        assertRegra(comQuantidade(1), "O lote está finalizado e não aceita novos registros de mortalidade");
    }

    @Test
    void listaPorDataEId() {
        var terceiro = service.criar(loteId, comData(DATA.plusDays(1)));
        var primeiro = service.criar(loteId, comData(DATA));
        var segundo = service.criar(loteId, comData(DATA));

        assertThat(service.listar(loteId)).extracting(MortalidadeResponse::id)
                .containsExactly(primeiro.id(), segundo.id(), terceiro.id());
    }

    @Test
    void listarLoteInexistente() {
        assertNaoEncontrado(() -> service.listar(999L), "Lote não encontrado");
    }

    @Test
    void excluiRegistro() {
        var criado = service.criar(loteId, comQuantidade(1));

        service.excluir(loteId, criado.id());

        assertThat(total()).isZero();
    }

    @Test
    void excluirEmLoteInexistente() {
        assertNaoEncontrado(() -> service.excluir(999L, 1L), "Lote não encontrado");
    }

    @Test
    void loteFinalizadoNaoPermiteExcluir() {
        var criado = service.criar(loteId, comQuantidade(1));
        finalizar(loteId);

        assertThatThrownBy(() -> service.excluir(loteId, criado.id()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O lote está finalizado e não permite excluir registros de mortalidade");
        assertThat(total()).isOne();
    }

    @Test
    void excluirRegistroInexistente() {
        assertNaoEncontrado(() -> service.excluir(loteId, 999L), "Registro de mortalidade não encontrado");
    }

    @Test
    void naoExcluiRegistroDeOutroLote() {
        var doOutro = service.criar(criarLote("L-02"), comQuantidade(1));

        assertNaoEncontrado(() -> service.excluir(loteId, doOutro.id()), "Registro de mortalidade não encontrado");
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

    private static MortalidadeRequest comData(LocalDate data) {
        return new MortalidadeRequest(data, 1, null);
    }

    private static MortalidadeRequest comQuantidade(Integer quantidade) {
        return new MortalidadeRequest(DATA, quantidade, null);
    }

    private static MortalidadeRequest comMotivo(String motivo) {
        return new MortalidadeRequest(DATA, 1, motivo);
    }

    private void assertRegra(MortalidadeRequest request, String mensagem) {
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
        return jdbc.queryForObject("SELECT count(*) FROM tb_mortalidade", Integer.class);
    }

    private Integer soma() {
        return jdbc.queryForObject("SELECT sum(quantidade) FROM tb_mortalidade", Integer.class);
    }
}
