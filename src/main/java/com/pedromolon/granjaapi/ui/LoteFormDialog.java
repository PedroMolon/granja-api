package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.standard.StandardResponse;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Cadastro e correção de lote. Não valida campos: a mensagem exibida é a do service. */
class LoteFormDialog extends Dialog {

    private final LoteService lotes;
    private final Runnable aoSalvar;
    private final Long loteId;

    private final TextField codigo = new TextField("Código");
    private final ComboBox<StandardResponse> standard = new ComboBox<>("Standard");
    private final DatePicker alojamento = new DatePicker("Data de alojamento");
    private final IntegerField quantidade = new IntegerField("Quantidade inicial");
    private final TextField galpao = new TextField("Galpão");
    private final TextField origem = new TextField("Origem");

    LoteFormDialog(LoteService lotes, List<StandardResponse> standards, Clock clock, Runnable aoSalvar) {
        this(lotes, standards, clock, aoSalvar, null);
    }

    /** Com um lote, o diálogo abre preenchido e salva a correção. */
    LoteFormDialog(LoteService lotes, List<StandardResponse> standards, Clock clock, Runnable aoSalvar,
                   LoteResponse lote) {
        this.lotes = lotes;
        this.aoSalvar = aoSalvar;
        this.loteId = lote == null ? null : lote.id();
        setHeaderTitle(lote == null ? "Novo lote" : "Editar lote");

        codigo.setRequiredIndicatorVisible(true);
        codigo.setMaxLength(60);
        standard.setItems(standards);
        standard.setItemLabelGenerator(item -> item.empresaNome() + " — " + item.nome());
        LocalDate hoje = LocalDate.now(clock);
        alojamento.setI18n(calendarioEmPortugues());
        alojamento.setValue(hoje);
        alojamento.setMax(hoje);
        quantidade.setMin(1);
        galpao.setMaxLength(60);
        origem.setMaxLength(120);
        if (lote != null) {
            preencher(lote, standards);
        }

        var salvar = new Button("Salvar", evento -> salvar());
        salvar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        if (standards.isEmpty()) {
            add(new Paragraph("Nenhum standard cadastrado. Importe um pelo roteiro do README."));
            salvar.setEnabled(false);
        }
        add(new FormLayout(codigo, standard, alojamento, quantidade, galpao, origem));
        getFooter().add(new Button("Cancelar", evento -> close()), salvar);
    }

    private void preencher(LoteResponse lote, List<StandardResponse> standards) {
        codigo.setValue(lote.codigo());
        standards.stream().filter(item -> item.id().equals(lote.standardId())).findFirst()
                .ifPresent(standard::setValue);
        alojamento.setValue(lote.dataAlojamento());
        quantidade.setValue(lote.quantidadeInicial());
        galpao.setValue(Objects.requireNonNullElse(lote.galpao(), ""));
        origem.setValue(Objects.requireNonNullElse(lote.origem(), ""));
    }

    private void salvar() {
        StandardResponse escolhido = standard.getValue();
        var request = new LoteRequest(escolhido == null ? null : escolhido.id(), codigo.getValue(),
                alojamento.getValue(), quantidade.getValue(), galpao.getValue(), origem.getValue());
        try {
            if (loteId == null) {
                lotes.criar(request);
            } else {
                lotes.editar(loteId, request);
            }
        } catch (RegraDeNegocioException | RecursoNaoEncontradoException erro) {
            Notification.show(erro.getMessage()).addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }
        close();
        aoSalvar.run();
        Notification.show(loteId == null ? "Lote criado" : "Lote atualizado");
    }

    /** O locale define o formato da data; os nomes do calendário precisam ser informados. */
    static DatePicker.DatePickerI18n calendarioEmPortugues() {
        return new DatePicker.DatePickerI18n()
                .setMonthNames(List.of("Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                        "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"))
                .setWeekdays(List.of("Domingo", "Segunda-feira", "Terça-feira", "Quarta-feira",
                        "Quinta-feira", "Sexta-feira", "Sábado"))
                .setWeekdaysShort(List.of("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"))
                .setToday("Hoje")
                .setCancel("Cancelar");
    }
}
