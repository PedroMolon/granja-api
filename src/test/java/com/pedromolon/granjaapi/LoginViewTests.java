package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.ui.LoginView;
import com.pedromolon.granjaapi.ui.LotesView;
import com.vaadin.browserless.SpringBrowserlessTest;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.login.LoginForm;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LoginViewTests extends SpringBrowserlessTest {

    @Test
    @WithAnonymousUser
    void abreSemLoginComOsTextosEmPortugues() {
        navigate(LoginView.class);

        // o getI18n() é protegido: confere o que é enviado ao navegador
        String textos = String.valueOf($(LoginForm.class).single().getElement().getPropertyRaw("i18n"));
        assertThat(textos).contains("\"Entrar\"", "\"Usuário\"", "\"Senha\"", "Usuário ou senha incorretos",
                "Confira o usuário e a senha e tente de novo.");
        assertThat($(LoginForm.class).single().getAction()).isEqualTo("login");
        assertThat($(LoginForm.class).single().isError()).isFalse();
    }

    @Test
    @WithMockUser
    void botaoSairEncerraASessao() {
        navigate(LotesView.class);

        var botao = test($(Button.class).withText("Sair").single());
        // o logout encerra a sessão e só depois redireciona, o que a resposta falsa do browserless não suporta
        assertThatThrownBy(botao::click).isInstanceOf(UnsupportedOperationException.class);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
