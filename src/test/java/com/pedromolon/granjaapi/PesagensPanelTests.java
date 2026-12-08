package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.pesagem.PesagemRequest;
import com.pedromolon.granjaapi.pesagem.PesagemService;
import com.pedromolon.granjaapi.ui.LoteRelatorioView;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.dom.DomEvent;
import com.vaadin.flow.internal.JacksonUtils;
import com.vaadin.flow.internal.nodefeature.ElementListenerMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@WithMockUser
class PesagensPanelTests extends SpringBrowserlessTest {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired
    private LoteService lotes;

    @Autowired
    private PesagemService pesagens;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @BeforeEach
    @AfterEach
    void limparTabelas() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void oFormularioComecaHojeEAceitaDoAlojamentoAteHoje() {
        var lote = criarLote();

        abrirAba(lote);

        var data = findInView(DatePicker.class).single();
        assertThat(data.getValue()).isEqualTo(hoje());
        assertThat(data.getMin()).isEqualTo(lote.dataAlojamento());
        assertThat(data.getMax()).isEqualTo(hoje());
    }

    @Test
    void semPesagensMostraOAviso() {
        abrirAba(criarLote());

        assertThat(paragrafos()).contains("Nenhuma pesagem lançada");
        assertThat(find(Grid.class, conteudoDaAba()).exists()).isFalse();
    }

    @Test
    void lancarGravaLimpaOsCamposEMostraALinha() {
        var lote = criarLote();
        abrirAba(lote);
        test(findInView(DatePicker.class).single()).setValue(hoje().minusDays(4));
        preencher("1850.5", 50, "manhã");

        test(botao("Lançar pesagem")).click();

        assertThat(notificacao()).isEqualTo("Pesagem lançada");
        assertThat(linha(0)).containsExactly(DATA.format(hoje().minusDays(4)), "1.850,50", "50", "manhã");
        assertThat(findInView(DatePicker.class).single().getValue()).isEqualTo(hoje());
        assertThat(findInView(BigDecimalField.class).single().isEmpty()).isTrue();
        assertThat(findInView(IntegerField.class).single().isEmpty()).isTrue();
        assertThat(findInView(TextField.class).single().isEmpty()).isTrue();
        assertThat(pesagens.listar(lote.id())).hasSize(1);
    }

    @Test
    void erroDoServiceMantemOsCamposENaoGrava() {
        var lote = criarLote();
        abrirAba(lote);
        findInView(IntegerField.class).single().setValue(50);
        findInView(TextField.class).single().setValue("manhã");

        test(botao("Lançar pesagem")).click();

        assertThat(notificacao()).isEqualTo("O peso médio é obrigatório");
        assertThat(findInView(IntegerField.class).single().getValue()).isEqualTo(50);
        assertThat(findInView(TextField.class).single().getValue()).isEqualTo("manhã");
        assertThat(pesagens.listar(lote.id())).isEmpty();
    }

    @Test
    void amostraIlegivelNaoViraPesagemSemAmostra() {
        var lote = criarLote();
        abrirAba(lote);
        preencher("76", null, "");
        digitarValorIlegivel(findInView(IntegerField.class).single(), "5-0");

        test(botao("Lançar pesagem")).click();

        assertThat(notificacao()).isEqualTo("A amostra deve ser um número inteiro");
        assertThat(pesagens.listar(lote.id())).isEmpty();
    }

    /** O que o navegador faz quando o texto não vira número: guarda o texto e avisa o servidor. */
    private static void digitarValorIlegivel(Component campo, String texto) {
        var elemento = campo.getElement();
        elemento.setProperty("_inputElementValue", texto);
        elemento.getNode().getFeature(ElementListenerMap.class).fireEvent(
                new DomEvent(elemento, "unparsable-change", JacksonUtils.createObjectNode()));
    }

    @Test
    void excluirPedeConfirmacaoRemoveALinhaEAvisa() {
        var lote = criarLote();
        pesar(lote);
        abrirAba(lote);

        clicarExcluir();
        var confirmacao = test(find(ConfirmDialog.class).single());
        assertThat(confirmacao.getHeader()).isEqualTo("Excluir esta pesagem?");
        confirmacao.confirm();

        assertThat(notificacao()).isEqualTo("Pesagem excluída");
        assertThat(paragrafos()).contains("Nenhuma pesagem lançada");
        assertThat(pesagens.listar(lote.id())).isEmpty();
    }

    @Test
    void cancelarAConfirmacaoNaoExclui() {
        var lote = criarLote();
        pesar(lote);
        abrirAba(lote);

        clicarExcluir();
        test(find(ConfirmDialog.class).single()).cancel();

        assertThat(test(grade()).size()).isOne();
        assertThat(pesagens.listar(lote.id())).hasSize(1);
    }

    @Test
    void erroAoExcluirMostraAMensagemDoService() {
        var lote = criarLote();
        pesar(lote);
        abrirAba(lote);
        clicarExcluir();
        jdbc.update("DELETE FROM tb_pesagem");

        test(find(ConfirmDialog.class).single()).confirm();

        assertThat(notificacao()).isEqualTo("Pesagem não encontrada");
    }

    @Test
    void loteFinalizadoMostraSoAGradeEOAviso() {
        var lote = criarLote();
        pesar(lote);
        lotes.finalizar(lote.id(), hoje());

        abrirAba(lote);

        assertThat(paragrafos()).contains("Lote finalizado: não aceita lançamentos nem exclusões.");
        assertThat(test(grade()).size()).isOne();
        assertThat(grade().getColumnByKey("excluir")).isNull();
        assertThat(findInView(BigDecimalField.class).exists()).isFalse();
        assertThat(findInView(Button.class).withText("Lançar pesagem").exists()).isFalse();
    }

    @Test
    void lancarRecarregaORelatorioEMantemAAbaDePesagens() {
        var lote = criarLote();
        abrirAba(lote);
        preencher("76", null, "");

        test(botao("Lançar pesagem")).click();

        var abas = findInView(TabSheet.class).single();
        assertThat(abas.getSelectedTab().getLabel()).isEqualTo("Pesagens");
        test(abas).select("Relatório");
        // alojado há 24 dias: hoje é a semana 4
        assertThat(test(grade()).getCellText(3, 1)).isEqualTo("76,00");
        var status = (com.vaadin.flow.component.html.Span) test(grade()).getCellComponent(3, "status");
        assertThat(status.getText()).isEqualTo("Abaixo");
    }

    /** Uma aba já visitada continua na página, desabilitada: a consulta se limita à selecionada. */
    private Component conteudoDaAba() {
        var abas = findInView(TabSheet.class).single();
        return abas.getComponent(abas.getSelectedTab());
    }

    private LocalDate hoje() {
        return LocalDate.now(clock);
    }

    private LoteResponse criarLote() {
        Long empresaId = jdbc.queryForObject(
                "INSERT INTO tb_empresa (nome) VALUES ('Lohmann') RETURNING id", Long.class);
        Long standardId = jdbc.queryForObject(
                "INSERT INTO tb_standard (empresa_id, nome) VALUES (?, 'Brown Lite') RETURNING id",
                Long.class, empresaId);
        for (int semana = 1; semana <= 4; semana++) {
            jdbc.update("INSERT INTO tb_metrica (standard_id, semana, peso_esperado_g) VALUES (?, ?, ?)",
                    standardId, semana, 100 * semana);
        }
        return lotes.criar(new LoteRequest(standardId, "L-001", hoje().minusDays(24), 1000, null, null));
    }

    private void pesar(LoteResponse lote) {
        pesagens.criar(lote.id(), new PesagemRequest(hoje(), new BigDecimal("76"), null, null));
    }

    private void abrirAba(LoteResponse lote) {
        navigate(LoteRelatorioView.class, Map.of("loteId", lote.id().toString()));
        test(findInView(TabSheet.class).single()).select("Pesagens");
    }

    private void preencher(String peso, Integer amostra, String observacao) {
        test(findInView(BigDecimalField.class).single()).setValue(new BigDecimal(peso));
        findInView(IntegerField.class).single().setValue(amostra);
        findInView(TextField.class).single().setValue(observacao);
    }

    private Button botao(String texto) {
        return findInView(Button.class).withText(texto).single();
    }

    private String notificacao() {
        return test(find(Notification.class).single()).getText();
    }

    private List<String> paragrafos() {
        return findInView(Paragraph.class).all().stream().map(Paragraph::getText).toList();
    }

    @SuppressWarnings("unchecked")
    private Grid<Object> grade() {
        return find(Grid.class, conteudoDaAba()).single();
    }

    private List<String> linha(int linha) {
        var grade = test(grade());
        return IntStream.range(0, 4).mapToObj(coluna -> grade.getCellText(linha, coluna)).toList();
    }

    private void clicarExcluir() {
        test((Button) test(grade()).getCellComponent(0, "excluir")).click();
    }
}
