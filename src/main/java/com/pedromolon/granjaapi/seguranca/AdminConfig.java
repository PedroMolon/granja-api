package com.pedromolon.granjaapi.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/** O único usuário do sistema, vindo do ambiente. A senha só fica em memória já codificada. */
@Configuration
public class AdminConfig {

    private static final String SENHA_DO_EXEMPLO = "troque-esta-senha";
    private static final int TAMANHO_MINIMO_DA_SENHA = 12;

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(@Value("${granja.admin.usuario:}") String usuario,
                                          @Value("${granja.admin.senha:}") String senha,
                                          PasswordEncoder codificador) {
        exigir(usuario, "ADMIN_USUARIO");
        exigir(senha, "ADMIN_SENHA");
        exigirSenhaForte(senha);
        return new InMemoryUserDetailsManager(User.withUsername(usuario)
                .password(codificador.encode(senha))
                .build());
    }

    private static void exigirSenhaForte(String senha) {
        if (senha.equals(SENHA_DO_EXEMPLO)) {
            throw new IllegalStateException("Troque a ADMIN_SENHA: o valor do .env.example não é aceito");
        }
        if (senha.length() < TAMANHO_MINIMO_DA_SENHA) {
            throw new IllegalStateException(
                    "A ADMIN_SENHA precisa ter pelo menos " + TAMANHO_MINIMO_DA_SENHA + " caracteres");
        }
    }

    private static void exigir(String valor, String variavel) {
        if (valor.isBlank()) {
            throw new IllegalStateException("Defina a variável de ambiente " + variavel + " (ou no .env)");
        }
    }
}
