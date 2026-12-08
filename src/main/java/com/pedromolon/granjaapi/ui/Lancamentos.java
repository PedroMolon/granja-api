package com.pedromolon.granjaapi.ui;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

import java.time.Clock;
import java.time.LocalDate;

/** O que as abas de pesagens e de mortalidade têm em comum. */
final class Lancamentos {

    static final String LOTE_FINALIZADO = "Lote finalizado: não aceita lançamentos nem exclusões.";

    private Lancamentos() {
    }

    static DatePicker campoDeData(LocalDate alojamento, Clock clock) {
        var data = new DatePicker("Data");
        LocalDate hoje = LocalDate.now(clock);
        data.setI18n(LoteFormDialog.calendarioEmPortugues());
        data.setValue(hoje);
        data.setMin(alojamento);
        data.setMax(hoje);
        return data;
    }

    /** Em caso de erro nada é recarregado, e o que foi digitado continua na tela. */
    static void executar(Runnable acao, Runnable aoMudar, String mensagemDeSucesso) {
        try {
            acao.run();
        } catch (RegraDeNegocioException | RecursoNaoEncontradoException erro) {
            Notification.show(erro.getMessage()).addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }
        aoMudar.run();
        Notification.show(mensagemDeSucesso);
    }

    static Button botaoExcluir(String pergunta, Runnable excluir) {
        return new Button("Excluir", evento -> {
            var confirmacao = new ConfirmDialog();
            confirmacao.setHeader(pergunta);
            confirmacao.setCancelable(true);
            confirmacao.setCancelText("Cancelar");
            confirmacao.setConfirmText("Excluir");
            confirmacao.addConfirmListener(confirmado -> excluir.run());
            confirmacao.open();
        });
    }
}
