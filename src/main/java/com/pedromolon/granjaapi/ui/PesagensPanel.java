package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.lote.RelatorioLoteResponse;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.pesagem.PesagemRequest;
import com.pedromolon.granjaapi.pesagem.PesagemResponse;
import com.pedromolon.granjaapi.pesagem.PesagemService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;

import java.time.Clock;
import java.util.List;

class PesagensPanel extends VerticalLayout {

    private final PesagemService pesagens;
    private final Long loteId;
    private final Runnable aoMudar;

    PesagensPanel(PesagemService pesagens, RelatorioLoteResponse lote, Clock clock, Runnable aoMudar) {
        this.pesagens = pesagens;
        this.loteId = lote.loteId();
        this.aoMudar = aoMudar;
        setPadding(false);

        boolean finalizado = lote.status() == StatusLote.FINALIZADO;
        if (finalizado) {
            add(new Paragraph(Lancamentos.LOTE_FINALIZADO));
        } else {
            add(formulario(lote, clock));
        }

        List<PesagemResponse> registros = pesagens.listar(loteId);
        if (registros.isEmpty()) {
            add(new Paragraph("Nenhuma pesagem lançada"));
        } else {
            add(grade(registros, finalizado));
        }
    }

    private HorizontalLayout formulario(RelatorioLoteResponse lote, Clock clock) {
        DatePicker data = Lancamentos.campoDeData(lote.dataAlojamento(), clock);
        var peso = new BigDecimalField("Peso médio (g)");
        peso.setLocale(LocalePtBr.PT_BR);
        var amostra = new IntegerField("Amostra");
        amostra.setMin(1);
        var observacao = new TextField("Observação");
        observacao.setMaxLength(500);

        var lancar = new Button("Lançar pesagem", evento -> Lancamentos.executar(() -> {
            // texto ilegível chega como vazio, que o service aceitaria como "sem amostra"
            if (amostra.isEmpty() && amostra.isInvalid()) {
                throw new RegraDeNegocioException("A amostra deve ser um número inteiro");
            }
            pesagens.criar(loteId, new PesagemRequest(data.getValue(), peso.getValue(),
                    amostra.getValue(), observacao.getValue()));
        }, aoMudar, "Pesagem lançada"));
        lancar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        var formulario = new HorizontalLayout(data, peso, amostra, observacao, lancar);
        formulario.setWrap(true);
        formulario.setAlignItems(Alignment.END);
        return formulario;
    }

    private Grid<PesagemResponse> grade(List<PesagemResponse> registros, boolean finalizado) {
        var grade = new Grid<PesagemResponse>();
        grade.addColumn(p -> LoteRelatorioView.DATA.format(p.data())).setHeader("Data");
        grade.addColumn(p -> LoteRelatorioView.decimal(p.pesoMedioG())).setHeader("Peso médio (g)");
        grade.addColumn(PesagemResponse::tamanhoAmostra).setHeader("Amostra");
        grade.addColumn(PesagemResponse::observacao).setHeader("Observação");
        if (!finalizado) {
            grade.addComponentColumn(p -> Lancamentos.botaoExcluir("Excluir esta pesagem?",
                    () -> Lancamentos.executar(() -> pesagens.excluir(loteId, p.id()), aoMudar, "Pesagem excluída")))
                    .setKey("excluir");
        }
        grade.setAllRowsVisible(true);
        grade.setItems(registros);
        return grade;
    }
}
