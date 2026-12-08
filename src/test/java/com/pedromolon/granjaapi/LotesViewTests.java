package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.ui.LoteRelatorioView;
import com.pedromolon.granjaapi.ui.LotesView;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;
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
import java.util.Locale;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@WithMockUser
class LotesViewTests extends SpringBrowserlessTest {

    @Autowired
    private LoteService lotes;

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
    void mostraOsAtivosPorPadraoETodosAoMudarOFiltro() {
        Long standardId = standard();
        criarLote(standardId, "A-1", LocalDate.of(2026, 3, 5));
        var encerrado = criarLote(standardId, "F-1", LocalDate.of(2026, 1, 10));
        lotes.finalizar(encerrado.id(), LocalDate.of(2026, 2, 20));

        navigate(LotesView.class);

        assertThat(codigos()).containsExactly("A-1");

        filtrar("Todos");
        assertThat(codigos()).containsExactly("A-1", "F-1");

        filtrar("Finalizados");
        assertThat(codigos()).containsExactly("F-1");
    }

    @Test
    void formataDatasEStatus() {
        var lote = criarLote(standard(), "F-1", LocalDate.of(2026, 1, 10));
        lotes.finalizar(lote.id(), LocalDate.of(2026, 2, 20));
        navigate(LotesView.class);
        filtrar("Finalizados");

        var grade = test(grade());

        assertThat(grade.getCellText(0, 1)).isEqualTo("Brown Lite");
        assertThat(grade.getCellText(0, 2)).isEqualTo("10/01/2026");
        assertThat(grade.getCellText(0, 7)).isEqualTo("20/02/2026");
        var status = (Span) grade.getCellComponent(0, "status");
        assertThat(status.getText()).isEqualTo("Finalizado");
        assertThat(status.getElement().getThemeList()).containsExactlyInAnyOrder("badge", "contrast");
    }

    @Test
    void clicarNaLinhaAbreOLoteCerto() {
        Long standardId = standard();
        criarLote(standardId, "A-1", LocalDate.of(2026, 3, 5));
        criarLote(standardId, "B-2", LocalDate.of(2026, 1, 10));
        navigate(LotesView.class);

        test(grade()).clickRow(1);

        assertThat(getCurrentView()).isInstanceOf(LoteRelatorioView.class);
        assertThat(findInView(H2.class).single().getText()).isEqualTo("B-2");
    }

    @Test
    void semLotesMostraOAvisoNoLugarDaGrade() {
        navigate(LotesView.class);

        assertThat(findInView(Grid.class).exists()).isFalse();
        assertThat(findInView(Paragraph.class).single().getText()).isEqualTo("Nenhum lote encontrado");
    }

    @Test
    void usaOLocaleBrasileiro() {
        assertThat(UI.getCurrent().getLocale()).isEqualTo(Locale.of("pt", "BR"));
    }

    @Test
    void novoLoteAbreODialogoComADataDeHoje() {
        standard();
        navigate(LotesView.class);

        abrirNovoLote();

        var data = find(DatePicker.class).single();
        assertThat(data.getValue()).isEqualTo(LocalDate.now(clock));
        assertThat(data.getMax()).isEqualTo(LocalDate.now(clock));
        assertThat(botao("Salvar").isEnabled()).isTrue();
    }

    @Test
    void salvarCriaOLoteFechaODialogoERecarregaAGrade() {
        standard();
        navigate(LotesView.class);
        abrirNovoLote();

        preencher("A-1");
        test(campo("Galpão")).setValue("G2");
        test(campo("Origem")).setValue("Incubatório Sul");
        test(botao("Salvar")).click();

        assertThat(find(Dialog.class).exists()).isFalse();
        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("Lote criado");
        assertThat(codigos()).containsExactly("A-1");
        assertThat(lotes.listar(null)).singleElement().satisfies(lote -> {
            assertThat(lote.quantidadeInicial()).isEqualTo(500);
            assertThat(lote.galpao()).isEqualTo("G2");
            assertThat(lote.origem()).isEqualTo("Incubatório Sul");
        });
    }

    @Test
    void erroDeRegraMostraAMensagemEMantemODialogoComOsDados() {
        standard();
        navigate(LotesView.class);
        abrirNovoLote();

        preencher("");
        test(botao("Salvar")).click();

        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("O código do lote é obrigatório");
        assertThat(find(Dialog.class).exists()).isTrue();
        assertThat(find(IntegerField.class).single().getValue()).isEqualTo(500);
        assertThat(lotes.listar(null)).isEmpty();
    }

    @Test
    void standardRemovidoMostraAMensagemEMantemODialogo() {
        standard();
        navigate(LotesView.class);
        abrirNovoLote();
        preencher("A-1");
        jdbc.update("DELETE FROM tb_standard");

        test(botao("Salvar")).click();

        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("Standard não encontrado");
        assertThat(find(Dialog.class).exists()).isTrue();
    }

    @Test
    void semStandardsAvisaEDesabilitaOSalvar() {
        navigate(LotesView.class);

        abrirNovoLote();

        assertThat(find(Paragraph.class, find(Dialog.class).single()).single().getText())
                .isEqualTo("Nenhum standard cadastrado. Importe um pelo roteiro do README.");
        assertThat(botao("Salvar").isEnabled()).isFalse();
    }

    private void abrirNovoLote() {
        test(botao("Novo lote")).click();
    }

    private Button botao(String texto) {
        return find(Button.class).withText(texto).single();
    }

    private TextField campo(String rotulo) {
        return find(TextField.class).withCaption(rotulo).single();
    }

    @SuppressWarnings("unchecked")
    private void preencher(String codigo) {
        test(campo("Código")).setValue(codigo);
        test(find(ComboBox.class).single()).selectItem("Lohmann — Brown Lite");
        test(find(IntegerField.class).single()).setValue(500);
    }

    private Long standard() {
        Long empresaId = jdbc.queryForObject(
                "INSERT INTO tb_empresa (nome) VALUES ('Lohmann') RETURNING id", Long.class);
        return jdbc.queryForObject(
                "INSERT INTO tb_standard (empresa_id, nome) VALUES (?, 'Brown Lite') RETURNING id",
                Long.class, empresaId);
    }

    private LoteResponse criarLote(Long standardId, String codigo, LocalDate alojamento) {
        return lotes.criar(new LoteRequest(standardId, codigo, alojamento, 100, null, null));
    }

    private void filtrar(String opcao) {
        test(findInView(Select.class).single()).selectItem(opcao);
    }

    @SuppressWarnings("unchecked")
    private Grid<LoteResponse> grade() {
        return findInView(Grid.class).single();
    }

    private java.util.List<String> codigos() {
        var grade = test(grade());
        return IntStream.range(0, grade.size()).mapToObj(linha -> grade.getCellText(linha, 0)).toList();
    }
}
