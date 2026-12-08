package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRequest;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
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
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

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
class MortalidadePanelTests extends SpringBrowserlessTest {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired
    private LoteService lotes;

    @Autowired
    private MortalidadeService mortalidades;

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
    void semRegistrosMostraOAviso() {
        abrirAba(criarLote());

        assertThat(paragrafos()).contains("Nenhuma mortalidade lançada");
        assertThat(find(Grid.class, conteudoDaAba()).exists()).isFalse();
        var data = findInView(DatePicker.class).single();
        assertThat(data.getValue()).isEqualTo(hoje());
        assertThat(data.getMax()).isEqualTo(hoje());
    }

    @Test
    void lancarGravaLimpaOsCamposESomaOTotal() {
        var lote = criarLote();
        registrar(lote, 1200);
        abrirAba(lote);
        preencher(5, "refugo");

        test(botao("Lançar mortalidade")).click();

        assertThat(notificacao()).isEqualTo("Mortalidade lançada");
        assertThat(linha(1)).containsExactly(DATA.format(hoje()), "5", "refugo");
        assertThat(paragrafos()).contains("Total de mortes: 1.205 de 2.000 aves");
        assertThat(findInView(IntegerField.class).single().isEmpty()).isTrue();
        assertThat(findInView(TextField.class).single().isEmpty()).isTrue();
        assertThat(findInView(TabSheet.class).single().getSelectedTab().getLabel()).isEqualTo("Mortalidade");
    }

    @Test
    void erroDoServiceMantemOsCamposENaoGrava() {
        var lote = criarLote();
        abrirAba(lote);
        preencher(null, "refugo");

        test(botao("Lançar mortalidade")).click();

        assertThat(notificacao()).isEqualTo("A quantidade de aves mortas é obrigatória");
        assertThat(findInView(TextField.class).single().getValue()).isEqualTo("refugo");
        assertThat(mortalidades.listar(lote.id())).isEmpty();
    }

    @Test
    void acumuladoAcimaDaQuantidadeInicialERecusado() {
        var lote = criarLote();
        registrar(lote, 1999);
        abrirAba(lote);
        preencher(2, "");

        test(botao("Lançar mortalidade")).click();

        assertThat(notificacao())
                .isEqualTo("A mortalidade acumulada não pode passar da quantidade inicial do lote");
        assertThat(findInView(IntegerField.class).single().getValue()).isEqualTo(2);
        assertThat(mortalidades.listar(lote.id())).hasSize(1);
    }

    @Test
    void excluirPedeConfirmacaoRemoveEAvisa() {
        var lote = criarLote();
        registrar(lote, 3);
        abrirAba(lote);

        test((Button) test(grade()).getCellComponent(0, "excluir")).click();
        var confirmacao = test(find(ConfirmDialog.class).single());
        assertThat(confirmacao.getHeader()).isEqualTo("Excluir este registro de mortalidade?");
        confirmacao.confirm();

        assertThat(notificacao()).isEqualTo("Registro excluído");
        assertThat(paragrafos()).contains("Nenhuma mortalidade lançada");
        assertThat(mortalidades.listar(lote.id())).isEmpty();
    }

    @Test
    void loteFinalizadoMostraAGradeSemFormularioNemExclusao() {
        var lote = criarLote();
        registrar(lote, 3);
        lotes.finalizar(lote.id(), hoje());

        abrirAba(lote);

        assertThat(paragrafos()).contains("Lote finalizado: não aceita lançamentos nem exclusões.",
                "Total de mortes: 3 de 2.000 aves");
        assertThat(test(grade()).size()).isOne();
        assertThat(grade().getColumnByKey("excluir")).isNull();
        assertThat(findInView(IntegerField.class).exists()).isFalse();
        assertThat(findInView(Button.class).withText("Lançar mortalidade").exists()).isFalse();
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
        return lotes.criar(new LoteRequest(standardId, "L-001", hoje().minusDays(24), 2000, null, null));
    }

    private void registrar(LoteResponse lote, int quantidade) {
        mortalidades.criar(lote.id(), new MortalidadeRequest(hoje().minusDays(1), quantidade, null));
    }

    private void abrirAba(LoteResponse lote) {
        navigate(LoteRelatorioView.class, Map.of("loteId", lote.id().toString()));
        test(findInView(TabSheet.class).single()).select("Mortalidade");
    }

    private void preencher(Integer quantidade, String motivo) {
        findInView(IntegerField.class).single().setValue(quantidade);
        findInView(TextField.class).single().setValue(motivo);
    }

    private Button botao(String texto) {
        return findInView(Button.class).withText(texto).single();
    }

    private String notificacao() {
        return test(find(Notification.class).single()).getText();
    }

    private List<String> paragrafos() {
        return find(Paragraph.class, conteudoDaAba()).all().stream().map(Paragraph::getText).toList();
    }

    /** Uma aba já visitada continua na página, desabilitada: a consulta se limita à selecionada. */
    private Component conteudoDaAba() {
        var abas = findInView(TabSheet.class).single();
        return abas.getComponent(abas.getSelectedTab());
    }

    @SuppressWarnings("unchecked")
    private Grid<Object> grade() {
        return find(Grid.class, conteudoDaAba()).single();
    }

    private List<String> linha(int linha) {
        var grade = test(grade());
        return IntStream.range(0, 3).mapToObj(coluna -> grade.getCellText(linha, coluna)).toList();
    }
}
