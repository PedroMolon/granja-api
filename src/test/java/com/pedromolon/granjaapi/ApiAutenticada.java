package com.pedromolon.granjaapi;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Faz toda requisição do MockMvc levar o HTTP Basic do admin de teste. */
@TestConfiguration(proxyBeanMethods = false)
class ApiAutenticada {

    static final String CREDENCIAL = HttpHeaders.encodeBasicAuth("admin-teste", "senha-de-teste", StandardCharsets.UTF_8);

    @Bean
    MockMvcBuilderCustomizer enviaCredencial() {
        return builder -> builder.defaultRequest(get("/").header(HttpHeaders.AUTHORIZATION, "Basic " + CREDENCIAL));
    }
}
