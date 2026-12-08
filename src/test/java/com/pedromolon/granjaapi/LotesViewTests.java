package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.ui.LotesView;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LotesViewTests extends SpringBrowserlessTest {

    @Autowired
    private LoteService lotes;

    @Autowired
    private JdbcTemplate jdbc;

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
    void semLotesMostraOAvisoNoLugarDaGrade() {
        navigate(LotesView.class);

        assertThat(findInView(Grid.class).exists()).isFalse();
        assertThat(findInView(Paragraph.class).single().getText()).isEqualTo("Nenhum lote encontrado");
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
