package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.lote.RelatorioLoteResponse;
import com.pedromolon.granjaapi.lote.RelatorioLoteService;
import com.pedromolon.granjaapi.lote.SemanaRelatorioResponse;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.lote.calculo.StatusPeso;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

// até 18 dígitos: todo valor aceito cabe num long
@Route(value = "lotes/:loteId([0-9]{1,18})", layout = MainLayout.class)
@PageTitle("Lote")
public class LoteRelatorioView extends VerticalLayout implements BeforeEnterObserver {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String VAZIO = "—";

    private final RelatorioLoteService relatorios;

    public LoteRelatorioView(RelatorioLoteService relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent evento) {
        carregar(evento.getRouteParameters().getLong("loteId").orElseThrow());
    }

    private void carregar(Long loteId) {
        removeAll();
        RelatorioLoteResponse relatorio;
        try {
            relatorio = relatorios.gerar(loteId);
        } catch (RecursoNaoEncontradoException erro) {
            add(new Paragraph(erro.getMessage()), new RouterLink("Voltar para os lotes", LotesView.class));
            return;
        }
        mostrarCabecalho(relatorio);
        mostrarSemanas(relatorio.semanas());
    }

    private void mostrarCabecalho(RelatorioLoteResponse relatorio) {
        var titulo = new HorizontalLayout(new H2(relatorio.codigo()), selo(relatorio.status()));
        titulo.setAlignItems(Alignment.CENTER);

        var dados = new HorizontalLayout(
                new Span("Standard: " + relatorio.standardNome()),
                new Span("Alojamento: " + DATA.format(relatorio.dataAlojamento())),
                new Span("Quantidade inicial: " + inteiro(relatorio.quantidadeInicial())),
                new Span("Referência do relatório: " + DATA.format(relatorio.dataReferencia())));
        LocalDate finalizacao = relatorio.dataFinalizacao();
        if (finalizacao != null) {
            dados.add(new Span("Finalização: " + DATA.format(finalizacao)));
        }
        dados.setWrap(true);

        add(new RouterLink("← Lotes", LotesView.class), titulo, dados);
    }

    private void mostrarSemanas(List<SemanaRelatorioResponse> semanas) {
        if (semanas.isEmpty()) {
            add(new Paragraph("Este standard ainda não tem semanas para o relatório"));
            return;
        }
        var grade = new Grid<SemanaRelatorioResponse>();
        grade.addColumn(s -> s.semana() + (s.emAndamento() ? " (em andamento)" : "")).setHeader("Semana");
        grade.addColumn(s -> decimal(s.pesoRealG())).setHeader("Peso real (g)");
        grade.addColumn(s -> decimal(s.pesoEsperadoG())).setHeader("Esperado (g)");
        grade.addColumn(s -> decimal(s.pesoMinG()) + " – " + decimal(s.pesoMaxG())).setHeader("Faixa (g)");
        grade.addColumn(s -> decimal(s.diferencaG())).setHeader("Diferença (g)");
        grade.addColumn(s -> decimal(s.diferencaPercentual())).setHeader("Diferença (%)");
        grade.addComponentColumn(s -> selo(s.status())).setHeader("Status").setKey("status");
        grade.addColumn(s -> inteiro(s.avesVivas())).setHeader("Aves vivas");
        grade.addColumn(s -> decimal(s.mortalidadeAcumuladaPercentual())).setHeader("Mortalidade acumulada (%)");
        grade.getColumns().forEach(coluna -> coluna.setAutoWidth(true));
        grade.setAllRowsVisible(true);
        grade.setItems(semanas);

        add(grade, new H3("Peso real × esperado"),
                // o div é necessário: o navegador só cria o SVG corretamente como conteúdo de um elemento HTML
                new Html("<div style=\"width:100%;max-width:960px\">" + GraficoPeso.svg(semanas) + "</div>"));
    }

    private static Span selo(StatusLote status) {
        return status == StatusLote.ATIVO ? selo("Ativo", "success") : selo("Finalizado", "contrast");
    }

    private static Span selo(StatusPeso status) {
        return switch (status) {
            case DENTRO -> selo("Dentro", "success");
            case ABAIXO -> selo("Abaixo", "error");
            case ACIMA -> selo("Acima", "warning");
            case SEM_PESAGEM -> selo("Sem pesagem", "contrast");
        };
    }

    private static Span selo(String texto, String tema) {
        var selo = new Span(texto);
        selo.getElement().getThemeList().add("badge");
        selo.getElement().getThemeList().add(tema);
        return selo;
    }

    private static String decimal(BigDecimal valor) {
        return valor == null ? VAZIO : formatar("#,##0.00", valor);
    }

    private static String inteiro(int valor) {
        return formatar("#,##0", valor);
    }

    private static String formatar(String padrao, Object valor) {
        var formato = new DecimalFormat(padrao, DecimalFormatSymbols.getInstance(LocalePtBr.PT_BR));
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato.format(valor);
    }
}
