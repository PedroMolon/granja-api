package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.ui.LoteRelatorioView;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@WithMockUser
class LoteEdicaoViewTests extends SpringBrowserlessTest {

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
    void oDialogoVemPreenchidoComOCadastroAtual() {
        var lote = criarLote();
        abrir(lote);

        test(botao("Editar lote")).click();

        assertThat(campo("Código").getValue()).isEqualTo("L-001");
        assertThat(campo("Galpão").getValue()).isEqualTo("Galpão 1");
        assertThat(campo("Origem").getValue()).isEmpty();
        assertThat(find(IntegerField.class).single().getValue()).isEqualTo(1000);
        assertThat(find(DatePicker.class).withCaption("Data de alojamento").single().getValue())
                .isEqualTo(lote.dataAlojamento());
        assertThat(find(ComboBox.class).single().getValue()).extracting("id").isEqualTo(lote.standardId());
    }

    @Test
    void salvarCorrigeOLoteERecarregaOCabecalho() {
        var lote = criarLote();
        abrir(lote);
        test(botao("Editar lote")).click();
        campo("Código").setValue("L-002");
        find(IntegerField.class).single().setValue(900);

        test(find(Button.class).withText("Salvar").single()).click();

        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("Lote atualizado");
        assertThat(findInView(H2.class).single().getText()).isEqualTo("L-002");
        assertThat(lotes.buscar(lote.id()).quantidadeInicial()).isEqualTo(900);
        assertThat(lotes.buscar(lote.id()).galpao()).isEqualTo("Galpão 1");
    }

    @Test
    void erroDoServiceMantemODialogoAberto() {
        var lote = criarLote();
        abrir(lote);
        test(botao("Editar lote")).click();
        campo("Código").setValue("");

        test(find(Button.class).withText("Salvar").single()).click();

        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("O código do lote é obrigatório");
        assertThat(campo("Código").getValue()).isEmpty();
        assertThat(lotes.buscar(lote.id()).codigo()).isEqualTo("L-001");
    }

    @Test
    void loteFinalizadoNaoTemOBotao() {
        var lote = criarLote();
        lotes.finalizar(lote.id(), null);

        abrir(lote);

        assertThat(findInView(Button.class).withText("Editar lote").exists()).isFalse();
    }

    private void abrir(LoteResponse lote) {
        navigate(LoteRelatorioView.class, Map.of("loteId", lote.id().toString()));
    }

    private Button botao(String texto) {
        return findInView(Button.class).withText(texto).single();
    }

    private TextField campo(String rotulo) {
        return find(TextField.class).withCaption(rotulo).single();
    }

    private LoteResponse criarLote() {
        Long empresaId = jdbc.queryForObject(
                "INSERT INTO tb_empresa (nome) VALUES ('Lohmann') RETURNING id", Long.class);
        Long standardId = jdbc.queryForObject(
                "INSERT INTO tb_standard (empresa_id, nome) VALUES (?, 'Brown Lite') RETURNING id",
                Long.class, empresaId);
        return lotes.criar(new LoteRequest(standardId, "L-001", LocalDate.now(clock).minusDays(10), 1000,
                "Galpão 1", null));
    }
}
