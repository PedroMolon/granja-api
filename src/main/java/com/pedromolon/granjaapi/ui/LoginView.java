package com.pedromolon.granjaapi.ui;

import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("login")
@PageTitle("Entrar")
@AnonymousAllowed
public class LoginView extends VerticalLayout implements BeforeEnterObserver {

    private final LoginForm formulario = new LoginForm(emPortugues());

    public LoginView() {
        // o POST vai para /ui/login, tratado pelo Spring Security
        formulario.setAction("login");
        formulario.setForgotPasswordButtonVisible(false);
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);
        setSizeFull();
        add(new H1("GranjaApi"), formulario);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent evento) {
        formulario.setError(evento.getLocation().getQueryParameters().getParameters().containsKey("error"));
    }

    private static LoginI18n emPortugues() {
        var textos = LoginI18n.createDefault();
        textos.getForm().setTitle("Entrar");
        textos.getForm().setUsername("Usuário");
        textos.getForm().setPassword("Senha");
        textos.getForm().setSubmit("Entrar");
        textos.getErrorMessage().setTitle("Usuário ou senha incorretos");
        textos.getErrorMessage().setMessage("Confira o usuário e a senha e tente de novo.");
        textos.getErrorMessage().setUsername("Informe o usuário");
        textos.getErrorMessage().setPassword("Informe a senha");
        return textos;
    }
}
