package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.empresa.EmpresaService;
import com.pedromolon.granjaapi.lote.LoteRepository;
import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRequest;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
import com.pedromolon.granjaapi.pesagem.PesagemRequest;
import com.pedromolon.granjaapi.pesagem.PesagemService;
import com.pedromolon.granjaapi.standard.StandardRepository;
import com.pedromolon.granjaapi.standard.importacao.StandardImportacaoService;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;

/** Entradas que só o banco recusaria: sem tratamento, virariam 500. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ErrosDeGravacaoTests {

    private static final String COM_NULO = "a\u0000b";
    private static final LocalDate ALOJAMENTO = LocalDate.of(2026, 1, 1);

    @Autowired
    private EmpresaService empresas;
    @Autowired
    private LoteService lotes;
    @Autowired
    private PesagemService pesagens;
    @Autowired
    private MortalidadeService mortalidades;
    @Autowired
    private StandardImportacaoService importacao;
    @Autowired
    private JdbcTemplate jdbc;

    // simulam o cadastro concorrente: a consulta prévia não vê o registro que já existe
    @MockitoSpyBean
    private EmpresaRepository empresaRepository;
    @MockitoSpyBean
    private LoteRepository loteRepository;
    @MockitoSpyBean
    private StandardRepository standardRepository;

    @BeforeEach
    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void empresaCadastradaAoMesmoTempoViraRegraDeNegocio() {
        empresas.criar("Lohmann");
        doReturn(false).when(empresaRepository).existsByNomeIgnoreCase(anyString());

        recusa(() -> empresas.criar("LOHMANN"), "Já existe uma empresa com esse nome");
    }

    @Test
    void loteCadastradoAoMesmoTempoViraRegraDeNegocio() {
        Long standardId = standard();
        lotes.criar(lote(standardId, "L-001", null, null));
        doReturn(false).when(loteRepository).existsByCodigoIgnoreCase(anyString());

        recusa(() -> lotes.criar(lote(standardId, "l-001", null, null)), "Já existe um lote com esse código");
    }

    @Test
    void standardImportadoAoMesmoTempoViraRegraDeNegocio() {
        Long empresaId = empresas.criar("Lohmann").id();
        importacao.importar(empresaId, "Brown", null, csv());
        doReturn(Optional.empty()).when(standardRepository).findByEmpresaIdAndNomeIgnoreCase(anyLong(), any());

        recusa(() -> importacao.importar(empresaId, "Brown", null, csv()),
                "Este standard foi importado ao mesmo tempo; tente de novo");
    }

    @Test
    void textoComCaractereNuloERecusadoEmTodosOsCampos() {
        Long standardId = standard();
        Long loteId = lotes.criar(lote(standardId, "L-001", null, null)).id();
        Long empresaId = jdbc.queryForObject("SELECT id FROM tb_empresa", Long.class);

        recusaNulo(() -> empresas.criar(COM_NULO));
        recusaNulo(() -> importacao.importar(empresaId, COM_NULO, null, csv()));
        recusaNulo(() -> lotes.criar(lote(standardId, "L-002", COM_NULO, null)));
        recusaNulo(() -> lotes.criar(lote(standardId, "L-003", null, COM_NULO)));
        recusaNulo(() -> pesagens.criar(loteId, new PesagemRequest(ALOJAMENTO, BigDecimal.TEN, null, COM_NULO)));
        recusaNulo(() -> mortalidades.criar(loteId, new MortalidadeRequest(ALOJAMENTO, 1, COM_NULO)));
    }

    private Long standard() {
        Long empresaId = empresas.criar("Lohmann").id();
        return importacao.importar(empresaId, "Brown", null, csv()).standardId();
    }

    private static LoteRequest lote(Long standardId, String codigo, String galpao, String origem) {
        return new LoteRequest(standardId, codigo, ALOJAMENTO, 100, galpao, origem);
    }

    private static InputStream csv() {
        return new ByteArrayInputStream("semana;peso_esperado_g\n1;75\n".getBytes(StandardCharsets.UTF_8));
    }

    private static void recusa(ThrowingCallable acao, String mensagem) {
        assertThatThrownBy(acao).isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
    }

    private static void recusaNulo(ThrowingCallable acao) {
        recusa(acao, "O texto não pode conter o caractere nulo");
    }
}
