package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.lote.RelatorioLoteResponse;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRequest;
import com.pedromolon.granjaapi.mortalidade.MortalidadeResponse;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;

import java.time.Clock;
import java.util.List;

class MortalidadePanel extends VerticalLayout {

    private final MortalidadeService mortalidades;
    private final Long loteId;
    private final Runnable aoMudar;

    MortalidadePanel(MortalidadeService mortalidades, RelatorioLoteResponse lote, Clock clock, Runnable aoMudar) {
        this.mortalidades = mortalidades;
        this.loteId = lote.loteId();
        this.aoMudar = aoMudar;
        setPadding(false);

        boolean finalizado = lote.status() == StatusLote.FINALIZADO;
        if (finalizado) {
            add(new Paragraph(Lancamentos.LOTE_FINALIZADO));
        } else {
            add(formulario(lote, clock));
        }

        List<MortalidadeResponse> registros = mortalidades.listar(loteId);
        if (registros.isEmpty()) {
            add(new Paragraph("Nenhuma mortalidade lançada"));
        } else {
            int total = registros.stream().mapToInt(MortalidadeResponse::quantidade).sum();
            add(grade(registros, finalizado), new Paragraph("Total de mortes: " + LoteRelatorioView.inteiro(total)
                    + " de " + LoteRelatorioView.inteiro(lote.quantidadeInicial()) + " aves"));
        }
    }

    private HorizontalLayout formulario(RelatorioLoteResponse lote, Clock clock) {
        DatePicker data = Lancamentos.campoDeData(lote.dataAlojamento(), clock);
        var quantidade = new IntegerField("Quantidade");
        quantidade.setMin(1);
        var motivo = new TextField("Motivo");
        motivo.setMaxLength(160);

        var lancar = new Button("Lançar mortalidade", evento -> Lancamentos.executar(
                () -> mortalidades.criar(loteId,
                        new MortalidadeRequest(data.getValue(), quantidade.getValue(), motivo.getValue())),
                aoMudar, "Mortalidade lançada"));
        lancar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        var formulario = new HorizontalLayout(data, quantidade, motivo, lancar);
        formulario.setWrap(true);
        formulario.setAlignItems(Alignment.END);
        return formulario;
    }

    private Grid<MortalidadeResponse> grade(List<MortalidadeResponse> registros, boolean finalizado) {
        var grade = new Grid<MortalidadeResponse>();
        grade.addColumn(m -> LoteRelatorioView.DATA.format(m.data())).setHeader("Data");
        grade.addColumn(m -> LoteRelatorioView.inteiro(m.quantidade())).setHeader("Quantidade");
        grade.addColumn(MortalidadeResponse::motivo).setHeader("Motivo");
        if (!finalizado) {
            grade.addComponentColumn(m -> Lancamentos.botaoExcluir("Excluir este registro de mortalidade?",
                    () -> Lancamentos.executar(() -> mortalidades.excluir(loteId, m.id()), aoMudar,
                            "Registro excluído")))
                    .setKey("excluir");
        }
        grade.setAllRowsVisible(true);
        grade.setItems(registros);
        return grade;
    }
}
