package com.pedromolon.granjaapi.seguranca;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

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
        contexto.withPropertyValues("granja.admin.senha=senha-bem-longa")
                .run(c -> assertThat(c).getFailure().rootCause()
                        .hasMessage("Defina a variável de ambiente ADMIN_USUARIO (ou no .env)"));
    }

    @Test
    void comASenhaDoEnvExampleOContextoNaoSobe() throws IOException {
        Properties exemplo = new Properties();
        try (Reader leitor = Files.newBufferedReader(Path.of(".env.example"))) {
            exemplo.load(leitor);
        }

        contexto.withPropertyValues("granja.admin.usuario=admin",
                        "granja.admin.senha=" + exemplo.getProperty("ADMIN_SENHA"))
                .run(c -> assertThat(c).getFailure().rootCause()
                        .hasMessage("Troque a ADMIN_SENHA: o valor do .env.example não é aceito"));
    }

    @Test
    void comSenhaDeOnzeCaracteresOContextoNaoSobe() {
        contexto.withPropertyValues("granja.admin.usuario=admin", "granja.admin.senha=abcdefghijk")
                .run(c -> assertThat(c).getFailure().rootCause()
                        .hasMessage("A ADMIN_SENHA precisa ter pelo menos 12 caracteres"));
    }

    @Test
    void aceitaSenhaDeDozeCaracteres() {
        contexto.withPropertyValues("granja.admin.usuario=admin", "granja.admin.senha=abcdefghijkl")
                .run(c -> assertThat(c).hasNotFailed());
    }

    @Test
    void guardaASenhaCodificadaComBCrypt() {
        contexto.withPropertyValues("granja.admin.usuario=admin", "granja.admin.senha=senha-bem-longa")
                .run(c -> {
                    String senha = c.getBean(UserDetailsService.class).loadUserByUsername("admin").getPassword();
                    assertThat(senha).startsWith("$2");
                    assertThat(c.getBean(PasswordEncoder.class).matches("senha-bem-longa", senha)).isTrue();
                });
    }
}
