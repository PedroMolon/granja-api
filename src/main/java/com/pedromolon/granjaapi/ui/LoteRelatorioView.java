package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.lote.RelatorioLoteResponse;
import com.pedromolon.granjaapi.lote.RelatorioLoteService;
import com.pedromolon.granjaapi.lote.SemanaRelatorioResponse;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.lote.calculo.StatusPeso;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
import com.pedromolon.granjaapi.pesagem.PesagemService;
import com.pedromolon.granjaapi.standard.StandardService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import jakarta.annotation.security.PermitAll;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

// até 18 dígitos: todo valor aceito cabe num long
@Route(value = "lotes/:loteId([0-9]{1,18})", layout = MainLayout.class)
@PermitAll
public class LoteRelatorioView extends VerticalLayout implements BeforeEnterObserver, HasDynamicTitle {

    static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String VAZIO = "—";

    private final RelatorioLoteService relatorios;

    private final LoteService lotes;
    private final PesagemService pesagens;
    private final MortalidadeService mortalidades;
    private final StandardService standards;
    private final Clock clock;
    private String tituloDaAba;
    private int abaSelecionada;

    public LoteRelatorioView(RelatorioLoteService relatorios, LoteService lotes, PesagemService pesagens,
                             MortalidadeService mortalidades, StandardService standards, Clock clock) {
        this.relatorios = relatorios;
        this.lotes = lotes;
        this.pesagens = pesagens;
        this.mortalidades = mortalidades;
        this.standards = standards;
        this.clock = clock;
    }

    @Override
    public String getPageTitle() {
        return tituloDaAba;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent evento) {
        abaSelecionada = 0;
        carregar(evento.getRouteParameters().getLong("loteId").orElseThrow());
    }

    private void carregar(Long loteId) {
        removeAll();
        RelatorioLoteResponse relatorio;
        try {
            relatorio = relatorios.gerar(loteId);
        } catch (RecursoNaoEncontradoException erro) {
            tituloDaAba = erro.getMessage();
            add(new Paragraph(erro.getMessage()), new RouterLink("Voltar para os lotes", LotesView.class));
            return;
        }
        tituloDaAba = "Lote " + relatorio.codigo();
        mostrarCabecalho(relatorio);
        if (relatorio.status() == StatusLote.ATIVO) {
            var editar = new Button("Editar lote", evento -> new LoteFormDialog(lotes, standards.listar(), clock,
                    () -> carregar(loteId), lotes.buscar(loteId)).open());
            add(new HorizontalLayout(editar,
                    new Button("Finalizar lote", evento -> abrirFinalizacao(relatorio))));
        }
        mostrarAbas(relatorio);
    }

    /** A página é remontada a cada mudança; a aba escolhida é restaurada. */
    private void mostrarAbas(RelatorioLoteResponse relatorio) {
        var abas = new TabSheet();
        abas.setWidthFull();
        abas.add("Relatório", relatorio(relatorio.semanas()));
        abas.add("Pesagens", new PesagensPanel(pesagens, relatorio, clock, () -> carregar(relatorio.loteId())));
        abas.add("Mortalidade",
                new MortalidadePanel(mortalidades, relatorio, clock, () -> carregar(relatorio.loteId())));
        abas.setSelectedIndex(abaSelecionada);
        abas.addSelectedChangeListener(evento -> abaSelecionada = abas.getSelectedIndex());
        add(abas);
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

    private void abrirFinalizacao(RelatorioLoteResponse relatorio) {
        var dialogo = new Dialog();
        dialogo.setHeaderTitle("Finalizar lote");

        var data = new DatePicker("Data de finalização");
        LocalDate hoje = LocalDate.now(clock);
        data.setI18n(LoteFormDialog.calendarioEmPortugues());
        data.setValue(hoje);
        data.setMin(relatorio.dataAlojamento());
        data.setMax(hoje);

        var confirmar = new Button("Finalizar", evento -> {
            // o service entende data nula como hoje, e a finalização não tem volta
            if (data.isEmpty()) {
                Notification.show("Informe a data de finalização").addThemeVariants(NotificationVariant.LUMO_ERROR);
                return;
            }
            try {
                lotes.finalizar(relatorio.loteId(), data.getValue());
            } catch (RegraDeNegocioException erro) {
                Notification.show(erro.getMessage()).addThemeVariants(NotificationVariant.LUMO_ERROR);
                return;
            }
            dialogo.close();
            carregar(relatorio.loteId());
            Notification.show("Lote finalizado");
        });
        confirmar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        dialogo.add(new VerticalLayout(new Paragraph(
                "Depois de finalizar, não será possível lançar nem excluir pesagens e mortalidade deste lote."),
                data));
        dialogo.getFooter().add(new Button("Cancelar", evento -> dialogo.close()), confirmar);
        dialogo.open();
    }

    private Component relatorio(List<SemanaRelatorioResponse> semanas) {
        if (semanas.isEmpty()) {
            return new Paragraph("Este standard ainda não tem semanas para o relatório");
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
        grade.addColumn(s -> decimal(s.mortalidadeAcumuladaPercentual())).setHeader("Mortalidade (%)");
        grade.getColumns().forEach(coluna -> coluna.setAutoWidth(true));
        grade.setAllRowsVisible(true);
        grade.setItems(semanas);

        var conteudo = new VerticalLayout(grade, new H3("Peso real × esperado"),
                // o div é necessário: o navegador só cria o SVG corretamente como conteúdo de um elemento HTML
                new Html("<div style=\"width:100%;max-width:960px\">" + GraficoPeso.svg(semanas) + "</div>"));
        conteudo.setPadding(false);
        return conteudo;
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

    static String decimal(BigDecimal valor) {
        return valor == null ? VAZIO : formatar("#,##0.00", valor);
    }

    static String inteiro(int valor) {
        return formatar("#,##0", valor);
    }

    private static String formatar(String padrao, Object valor) {
        var formato = new DecimalFormat(padrao, DecimalFormatSymbols.getInstance(LocalePtBr.PT_BR));
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato.format(valor);
    }
}
