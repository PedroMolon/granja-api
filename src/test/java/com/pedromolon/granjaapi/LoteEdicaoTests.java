package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRequest;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
import com.pedromolon.granjaapi.pesagem.PesagemRequest;
import com.pedromolon.granjaapi.pesagem.PesagemService;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import({TestcontainersConfiguration.class, ApiAutenticada.class})
@SpringBootTest
@AutoConfigureMockMvc
class LoteEdicaoTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private LoteService lotes;
    @Autowired
    private PesagemService pesagens;
    @Autowired
    private MortalidadeService mortalidades;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Clock clock;

    private Long standardId;
    private Long loteId;

    @BeforeEach
    void preparar() {
        BancoDeTestes.limpar(jdbc);
        standardId = standard("Lohmann");
        loteId = lotes.criar(dados("L-001", diasAtras(30), 1000)).id();
    }

    @AfterEach
    void limpar() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void corrigeTodosOsCampos() {
        Long outroStandard = standard("Hy-Line");

        var editado = lotes.editar(loteId,
                new LoteRequest(outroStandard, " L-002 ", diasAtras(20), 500, "Galpão 2", "Incubatório"));

        assertThat(editado.codigo()).isEqualTo("L-002");
        assertThat(editado.dataAlojamento()).isEqualTo(diasAtras(20));
        assertThat(editado.quantidadeInicial()).isEqualTo(500);
        assertThat(jdbc.queryForMap("SELECT standard_id, galpao, origem FROM tb_lote"))
                .containsEntry("standard_id", outroStandard)
                .containsEntry("galpao", "Galpão 2")
                .containsEntry("origem", "Incubatório");
    }

    @Test
    void manterOProprioCodigoNaoContaComoRepetido() {
        assertThat(lotes.editar(loteId, dados("l-001", diasAtras(30), 900)).codigo()).isEqualTo("l-001");
    }

    @Test
    void recusaCodigoDeOutroLote() {
        lotes.criar(dados("L-002", diasAtras(10), 100));

        recusa(() -> lotes.editar(loteId, dados("l-002", diasAtras(30), 1000)), "Já existe um lote com esse código");
    }

    @Test
    void recusaLoteFinalizado() {
        lotes.finalizar(loteId, null);

        recusa(() -> lotes.editar(loteId, dados("L-001", diasAtras(30), 900)),
                "O lote está finalizado e não pode ser alterado");
    }

    @Test
    void alojamentoNaoPassaDaPrimeiraPesagem() {
        pesagens.criar(loteId, new PesagemRequest(diasAtras(25), BigDecimal.TEN, null, null));

        recusa(() -> lotes.editar(loteId, dados("L-001", diasAtras(24), 1000)),
                "Existem pesagens ou mortalidades anteriores à data de alojamento");
        assertThat(lotes.editar(loteId, dados("L-001", diasAtras(25), 1000)).dataAlojamento())
                .isEqualTo(diasAtras(25));
    }

    @Test
    void alojamentoNaoPassaDaPrimeiraMortalidade() {
        mortalidades.criar(loteId, new MortalidadeRequest(diasAtras(25), 1, null));

        recusa(() -> lotes.editar(loteId, dados("L-001", diasAtras(24), 1000)),
                "Existem pesagens ou mortalidades anteriores à data de alojamento");
    }

    @Test
    void quantidadeNaoFicaAbaixoDaMortalidadeAcumulada() {
        mortalidades.criar(loteId, new MortalidadeRequest(diasAtras(2), 6, null));
        mortalidades.criar(loteId, new MortalidadeRequest(diasAtras(1), 4, null));

        recusa(() -> lotes.editar(loteId, dados("L-001", diasAtras(30), 9)),
                "A quantidade inicial não pode ser menor que a mortalidade acumulada");
        assertThat(lotes.editar(loteId, dados("L-001", diasAtras(30), 10)).quantidadeInicial()).isEqualTo(10);
    }

    @Test
    void quantidadeNaoFicaAbaixoDaMaiorAmostra() {
        pesagens.criar(loteId, new PesagemRequest(diasAtras(2), BigDecimal.TEN, 50, null));

        recusa(() -> lotes.editar(loteId, dados("L-001", diasAtras(30), 49)),
                "A quantidade inicial não pode ser menor que o tamanho de amostra de uma pesagem");
    }

    @Test
    void recusaAlojamentoFuturo() {
        recusa(() -> lotes.editar(loteId, dados("L-001", diasAtras(-1), 1000)),
                "A data de alojamento não pode ser futura");
    }

    @Test
    void loteInexistente() {
        assertThatThrownBy(() -> lotes.editar(999L, dados("L-009", diasAtras(1), 10)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void putDevolveOLoteCorrigido() throws Exception {
        mvc.perform(put("/lotes/{id}", loteId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"standardId\":%d,\"codigo\":\"L-009\",\"dataAlojamento\":\"%s\",\"quantidadeInicial\":800}"
                                .formatted(standardId, diasAtras(30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("L-009"))
                .andExpect(jsonPath("$.quantidadeInicial").value(800));
    }

    private Long standard(String empresa) {
        Long empresaId = jdbc.queryForObject(
                "INSERT INTO tb_empresa (nome) VALUES (?) RETURNING id", Long.class, empresa);
        return jdbc.queryForObject(
                "INSERT INTO tb_standard (empresa_id, nome) VALUES (?, 'Brown') RETURNING id", Long.class, empresaId);
    }

    private LocalDate diasAtras(int dias) {
        return LocalDate.now(clock).minusDays(dias);
    }

    private LoteRequest dados(String codigo, LocalDate alojamento, int quantidade) {
        return new LoteRequest(standardId, codigo, alojamento, quantidade, null, null);
    }

    private static void recusa(ThrowingCallable acao, String mensagem) {
        assertThatThrownBy(acao).isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
    }
}
