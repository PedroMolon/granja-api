package com.pedromolon.granjaapi.seguranca;

import com.pedromolon.granjaapi.ui.LoginView;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatchers;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/** Duas cadeias: a interface usa formulário e sessão; todo o resto é a API, com HTTP Basic. */
@Configuration
@EnableWebSecurity
public class SegurancaConfig {

    @Bean
    @Order(1)
    SecurityFilterChain interfaceWeb(HttpSecurity http) throws Exception {
        PathPatternRequestMatcher.Builder caminho = PathPatternRequestMatcher.withDefaults();
        RequestMatcher daInterface = RequestMatchers.anyOf(
                caminho.matcher("/ui/**"),
                // arquivos estáticos do Vaadin e do tema, servidos fora de /ui/
                caminho.matcher("/lumo/**"),
                VaadinSecurityConfigurer.getDefaultWebSecurityIgnoreMatcher("/ui/*"));

        return http.securityMatcher(daInterface)
                .authorizeHttpRequests(regras -> regras.requestMatchers("/lumo/**").permitAll())
                .with(VaadinSecurityConfigurer.vaadin(), vaadin -> vaadin
                        // sem o destino explícito, o logout levaria à raiz, que é da API
                        .loginView(LoginView.class, "/ui/login")
                        .anyRequest(AuthorizeHttpRequestsConfigurer.AuthorizedUrl::authenticated))
                .build();
    }

    @Bean
    @Order(2)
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
                // sem sessão, o token de CSRF não se aplica: o FiltroOrigem cobre a API
                .csrf(AbstractHttpConfigurer::disable)
                .addFilterBefore(new FiltroOrigem(json), BasicAuthenticationFilter.class)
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
