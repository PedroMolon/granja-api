package com.pedromolon.granjaapi.seguranca;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class AdminConfigTests {

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(AdminConfig.class);

    @Test
    void semSenhaOContextoNaoSobe() {
        contexto.withPropertyValues("granja.admin.usuario=admin")
                .run(c -> assertThat(c).getFailure().rootCause()
                        .hasMessage("Defina a variável de ambiente ADMIN_SENHA (ou no .env)"));
    }

    @Test
    void semUsuarioOContextoNaoSobe() {
        contexto.withPropertyValues("granja.admin.senha=segredo")
                .run(c -> assertThat(c).getFailure().rootCause()
                        .hasMessage("Defina a variável de ambiente ADMIN_USUARIO (ou no .env)"));
    }

    @Test
    void guardaASenhaCodificadaComBCrypt() {
        contexto.withPropertyValues("granja.admin.usuario=admin", "granja.admin.senha=segredo")
                .run(c -> {
                    String senha = c.getBean(UserDetailsService.class).loadUserByUsername("admin").getPassword();
                    assertThat(senha).startsWith("$2");
                    assertThat(c.getBean(PasswordEncoder.class).matches("segredo", senha)).isTrue();
                });
    }
}
