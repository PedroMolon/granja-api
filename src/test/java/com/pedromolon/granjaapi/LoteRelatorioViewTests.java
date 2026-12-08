package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.lote.SemanaRelatorioResponse;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRequest;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
import com.pedromolon.granjaapi.pesagem.PesagemRequest;
import com.pedromolon.granjaapi.pesagem.PesagemService;
import com.pedromolon.granjaapi.ui.LoteRelatorioView;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.RouterLink;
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
class LoteRelatorioViewTests extends SpringBrowserlessTest {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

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

    @BeforeEach
    @AfterEach
    void limparTabelas() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void loteAtivoMostraCabecalhoBotaoETabela() {
        var lote = loteComPesagens();

        abrir(lote.id());

        assertThat(findInView(H2.class).single().getText()).isEqualTo("L-001");
        assertThat(textos()).contains("Ativo", "Standard: Brown Lite",
                "Alojamento: " + DATA.format(hoje().minusDays(24)), "Quantidade inicial: 1.000",
                "Referência do relatório: " + DATA.format(hoje()));
        assertThat(textos()).noneMatch(texto -> texto.startsWith("Finalização:"));

        assertThat(findInView(Button.class).withText("Finalizar lote").exists()).isTrue();

        assertThat(linha(0)).containsExactly("1", "76,00", "75,00", "71,00 – 79,00", "1,00", "1,33",
                "995", "0,50");
        assertThat(linha(1)).containsExactly("2", "118,00", "125,00", "119,00 – 131,00", "-7,00", "-5,60",
                "995", "0,50");
        assertThat(linha(3)).containsExactly("4 (em andamento)", "—", "1.234,56", "1.200,00 – 1.300,00",
                "—", "—", "995", "0,50");
        assertThat(selo(0)).isEqualTo(List.of("Dentro", "badge", "success"));
        assertThat(selo(1)).isEqualTo(List.of("Abaixo", "badge", "error"));
        assertThat(selo(2)).isEqualTo(List.of("Acima", "badge", "warning"));
        assertThat(selo(3)).isEqualTo(List.of("Sem pesagem", "badge", "contrast"));

        assertThat(findInView(Html.class).single().getElement().getOuterHTML())
                .contains("<svg", "class=\"real\"");
    }

    @Test
    void loteFinalizadoNaoTemBotaoEMostraAFinalizacao() {
        var lote = loteComPesagens();
        lotes.finalizar(lote.id(), hoje());

        abrir(lote.id());

        assertThat(textos()).contains("Finalizado", "Finalização: " + DATA.format(hoje()));
        assertThat(findInView(Button.class).withText("Finalizar lote").exists()).isFalse();
    }

    @Test
    void loteInexistenteMostraOAvisoEOLinkDeVolta() {
        abrir(999L);

        assertThat(findInView(Paragraph.class).single().getText()).isEqualTo("Lote não encontrado");
        assertThat(findInView(RouterLink.class).single().getText()).isEqualTo("Voltar para os lotes");
        assertThat(findInView(Button.class).exists()).isFalse();
    }

    @Test
    void standardSemMetricasMostraOAvisoNoLugarDaTabelaEDoGrafico() {
        var lote = criarLote(standard());

        abrir(lote.id());

        assertThat(findInView(Paragraph.class).single().getText())
                .isEqualTo("Este standard ainda não tem semanas para o relatório");
        assertThat(findInView(Grid.class).exists()).isFalse();
        assertThat(findInView(Html.class).exists()).isFalse();
    }

    @Test
    void oDialogoAvisaELimitaAData() {
        var lote = loteComPesagens();
        abrir(lote.id());

        test(botao("Finalizar lote")).click();

        assertThat(find(Paragraph.class, find(Dialog.class).single()).single().getText()).isEqualTo(
                "Depois de finalizar, não será possível lançar nem excluir pesagens e mortalidade deste lote.");
        var data = find(DatePicker.class).single();
        assertThat(data.getValue()).isEqualTo(hoje());
        assertThat(data.getMin()).isEqualTo(lote.dataAlojamento());
        assertThat(data.getMax()).isEqualTo(hoje());

        test(botao("Cancelar")).click();
        assertThat(find(Dialog.class).exists()).isFalse();
        assertThat(lotes.buscar(lote.id()).dataFinalizacao()).isNull();
    }

    @Test
    void finalizarFechaODialogoEscondeOBotaoEAvisa() {
        var lote = loteComPesagens();
        abrir(lote.id());
        test(botao("Finalizar lote")).click();

        test(botao("Finalizar")).click();

        assertThat(find(Dialog.class).exists()).isFalse();
        assertThat(find(Button.class).withText("Finalizar lote").exists()).isFalse();
        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("Lote finalizado");
        assertThat(textos()).contains("Finalizado", "Finalização: " + DATA.format(hoje()));
    }

    @Test
    void dataAnteriorAUmaPesagemMostraOErroEMantemODialogo() {
        var lote = loteComPesagens();
        abrir(lote.id());
        test(botao("Finalizar lote")).click();

        test(find(DatePicker.class).single()).setValue(hoje().minusDays(10));
        test(botao("Finalizar")).click();

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Existem pesagens ou mortalidades posteriores à data de finalização");
        assertThat(find(Dialog.class).exists()).isTrue();
        assertThat(lotes.buscar(lote.id()).dataFinalizacao()).isNull();
    }

    @Test
    void semDataNaoFinalizaEPedeOPreenchimento() {
        var lote = loteComPesagens();
        abrir(lote.id());
        test(botao("Finalizar lote")).click();

        find(DatePicker.class).single().clear();
        test(botao("Finalizar")).click();

        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("Informe a data de finalização");
        assertThat(find(Dialog.class).exists()).isTrue();
        assertThat(lotes.buscar(lote.id()).status()).isEqualTo(StatusLote.ATIVO);
    }

    @Test
    void oCabecalhoDaMortalidadeECurto() {
        abrir(loteComPesagens().id());

        assertThat(grade().getColumns().getLast().getHeaderText()).isEqualTo("Mortalidade (%)");
    }

    @Test
    void oTituloDaAbaTrazOCodigoDoLote() {
        var lote = loteComPesagens();

        var view = navigate(LoteRelatorioView.class, Map.of("loteId", lote.id().toString()));

        assertThat(view.getPageTitle()).isEqualTo("Lote L-001");
    }

    @Test
    void oTituloDaAbaDeLoteInexistenteAvisa() {
        var view = navigate(LoteRelatorioView.class, Map.of("loteId", "999"));

        assertThat(view.getPageTitle()).isEqualTo("Lote não encontrado");
    }

    private Button botao(String texto) {
        return find(Button.class).withText(texto).single();
    }

    private LocalDate hoje() {
        return LocalDate.now(clock);
    }

    private void abrir(Long loteId) {
        navigate(LoteRelatorioView.class, Map.of("loteId", loteId.toString()));
    }

    private Long standard() {
        Long empresaId = jdbc.queryForObject(
                "INSERT INTO tb_empresa (nome) VALUES ('Lohmann') RETURNING id", Long.class);
        return jdbc.queryForObject(
                "INSERT INTO tb_standard (empresa_id, nome) VALUES (?, 'Brown Lite') RETURNING id",
                Long.class, empresaId);
    }

    private LoteResponse criarLote(Long standardId) {
        return lotes.criar(new LoteRequest(standardId, "L-001", hoje().minusDays(24), 1000, null, null));
    }

    private LoteResponse loteComPesagens() {
        Long standardId = standard();
        metrica(standardId, 1, "75", "71", "79");
        metrica(standardId, 2, "125", "119", "131");
        metrica(standardId, 3, "190", "181", "199");
        metrica(standardId, 4, "1234.56", "1200", "1300");
        var lote = criarLote(standardId);
        pesar(lote, 18, "76");
        pesar(lote, 11, "118");
        pesar(lote, 4, "200");
        mortalidades.criar(lote.id(), new MortalidadeRequest(hoje().minusDays(20), 5, null));
        return lote;
    }

    private void metrica(Long standardId, int semana, String esperado, String minimo, String maximo) {
        jdbc.update("INSERT INTO tb_metrica (standard_id, semana, peso_esperado_g, peso_min_g, peso_max_g) "
                + "VALUES (?, ?, ?, ?, ?)", standardId, semana, new BigDecimal(esperado),
                new BigDecimal(minimo), new BigDecimal(maximo));
    }

    private void pesar(LoteResponse lote, int diasAtras, String peso) {
        pesagens.criar(lote.id(), new PesagemRequest(hoje().minusDays(diasAtras), new BigDecimal(peso), null, null));
    }

    private List<String> textos() {
        return findInView(Span.class).all().stream().map(Span::getText).toList();
    }

    @SuppressWarnings("unchecked")
    private Grid<SemanaRelatorioResponse> grade() {
        return findInView(Grid.class).single();
    }

    /** Textos da linha, sem a coluna de status (índice 6), que é um componente. */
    private List<String> linha(int linha) {
        var grade = test(grade());
        return IntStream.of(0, 1, 2, 3, 4, 5, 7, 8).mapToObj(coluna -> grade.getCellText(linha, coluna)).toList();
    }

    private List<String> selo(int linha) {
        var selo = (Span) test(grade()).getCellComponent(linha, "status");
        var temas = selo.getElement().getThemeList().stream().sorted().toList();
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(selo.getText()), temas.stream()).toList();
    }
}
