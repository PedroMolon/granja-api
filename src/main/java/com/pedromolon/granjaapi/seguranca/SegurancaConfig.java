package com.pedromolon.granjaapi.seguranca;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/** A API usa HTTP Basic, sem sessão. */
@Configuration
@EnableWebSecurity
public class SegurancaConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http, JsonMapper json) throws Exception {
        AuthenticationEntryPoint naoAutenticado = naoAutenticado(json);
        return http
                .authorizeHttpRequests(regras -> regras
                        // o encaminhamento para /error não pode transformar outros erros em 401
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.authenticationEntryPoint(naoAutenticado))
                .exceptionHandling(erros -> erros.authenticationEntryPoint(naoAutenticado))
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                // sem sessão nem cookie; o CSRF da interface continua na outra cadeia
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }

    /** Escreve direto na resposta: o 401 não pode depender do Accept enviado pelo cliente. */
    private static AuthenticationEntryPoint naoAutenticado(JsonMapper json) {
        return (requisicao, resposta, erro) -> {
            resposta.setStatus(HttpStatus.UNAUTHORIZED.value());
            resposta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"GranjaApi\"");
            resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            json.writeValue(resposta.getOutputStream(), Map.of(
                    "title", "Não autenticado",
                    "status", HttpStatus.UNAUTHORIZED.value(),
                    "detail", "Informe um usuário e uma senha válidos."));
        };
    }
}
