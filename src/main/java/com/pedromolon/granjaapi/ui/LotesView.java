package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.standard.StandardService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;

import jakarta.annotation.security.PermitAll;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Route(value = "", layout = MainLayout.class)
@PageTitle("Lotes")
@PermitAll
public class LotesView extends VerticalLayout implements AfterNavigationObserver {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final LoteService lotes;
    private final Select<Filtro> filtro = new Select<>();
    private final Grid<LoteResponse> grade = new Grid<>();
    private final Paragraph vazio = new Paragraph("Nenhum lote encontrado");

    public LotesView(LoteService lotes, StandardService standards, Clock clock) {
        this.lotes = lotes;

        filtro.setLabel("Status");
        filtro.setItems(Filtro.values());
        filtro.setItemLabelGenerator(opcao -> opcao.rotulo);
        filtro.setValue(Filtro.ATIVOS);
        filtro.addValueChangeListener(evento -> carregar());

        configurarColunas();
        grade.addItemClickListener(evento -> getUI().ifPresent(ui -> ui.navigate(LoteRelatorioView.class,
                new RouteParameters("loteId", String.valueOf(evento.getItem().id())))));

        var novo = new Button("Novo lote",
                evento -> new LoteFormDialog(lotes, standards.listar(), clock, this::carregar).open());

        var barra = new HorizontalLayout(filtro, novo);
        barra.setAlignItems(Alignment.END);
        add(new H2("Lotes"), barra, grade, vazio);
    }

    /** Carrega a cada navegação: voltar à própria rota reaproveita a view. */
    @Override
    public void afterNavigation(AfterNavigationEvent evento) {
        carregar();
    }

    private void configurarColunas() {
        grade.addColumn(LoteResponse::codigo).setHeader("Código");
        grade.addColumn(LoteResponse::standardNome).setHeader("Standard");
        grade.addColumn(lote -> formatar(lote.dataAlojamento())).setHeader("Alojamento");
        grade.addColumn(LoteResponse::quantidadeInicial).setHeader("Quantidade inicial");
        grade.addColumn(LoteResponse::galpao).setHeader("Galpão");
        grade.addColumn(LoteResponse::origem).setHeader("Origem");
        grade.addComponentColumn(lote -> selo(lote.status())).setHeader("Status").setKey("status");
        grade.addColumn(lote -> formatar(lote.dataFinalizacao())).setHeader("Finalização");
    }

    private void carregar() {
        List<LoteResponse> encontrados = lotes.listar(filtro.getValue().status);
        grade.setItems(encontrados);
        grade.setVisible(!encontrados.isEmpty());
        vazio.setVisible(encontrados.isEmpty());
    }

    private static String formatar(LocalDate data) {
        return data == null ? "" : DATA.format(data);
    }

    private static Span selo(StatusLote status) {
        boolean ativo = status == StatusLote.ATIVO;
        var selo = new Span(ativo ? "Ativo" : "Finalizado");
        selo.getElement().getThemeList().add("badge");
        selo.getElement().getThemeList().add(ativo ? "success" : "contrast");
        return selo;
    }

    private enum Filtro {
        ATIVOS("Ativos", StatusLote.ATIVO),
        FINALIZADOS("Finalizados", StatusLote.FINALIZADO),
        TODOS("Todos", null);

        private final String rotulo;
        private final StatusLote status;

        Filtro(String rotulo, StatusLote status) {
            this.rotulo = rotulo;
            this.status = status;
        }
    }
}
