package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import({TestcontainersConfiguration.class, ApiAutenticada.class})
@SpringBootTest
@AutoConfigureMockMvc
class StandardImportacaoApiTests {

    private static final String ROTA = "/empresas/{empresaId}/standards/importacao";
    private static final String CSV_DUAS_SEMANAS = "semana,peso_esperado_g\n1,75\n2,125\n";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EmpresaRepository empresas;

    @Autowired
    private JdbcTemplate jdbc;

    private Long empresaId;

    @BeforeEach
    void prepararBanco() {
        limparBanco();
        var empresa = new Empresa();
        empresa.setNome("Lohmann");
        empresaId = empresas.save(empresa).getId();
    }

    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void criaStandardComAFixtureLohmann() throws Exception {
        importar("Brown-Lite", "5", fixtureLohmann())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.criado").value(true))
                .andExpect(jsonPath("$.semanas").value(95))
                .andExpect(jsonPath("$.nome").value("Brown-Lite"))
                .andExpect(jsonPath("$.standardId").isNumber());
    }

    @Test
    void reimportarOMesmoNomeDevolve200() throws Exception {
        importar("Brown-Lite", "5", fixtureLohmann()).andExpect(status().isCreated());

        importar("Brown-Lite", "5", csv(CSV_DUAS_SEMANAS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criado").value(false))
                .andExpect(jsonPath("$.semanas").value(2));
    }

    @Test
    void aceitaCsvDoExcelBrasileiro() throws Exception {
        importar("Brown-Lite", null, csv("﻿semana;peso_esperado_g\r\n1;75,5\r\n2;125,25\r\n"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas").value(2));
    }

    @Test
    void empresaInexistenteVira404() throws Exception {
        mvc.perform(multipart(ROTA, -1L).file(csv(CSV_DUAS_SEMANAS)).param("nome", "Brown-Lite"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Empresa não encontrada"));
    }

    @Test
    void csvInvalidoVira422CitandoALinha() throws Exception {
        importar("Brown-Lite", null, csv("semana,peso_esperado_g\n1,abc\n"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(startsWith("Linha")));
    }

    @Test
    void arquivoVazioVira422() throws Exception {
        importar("Brown-Lite", null, csv("")).andExpect(status().isUnprocessableContent());
    }

    @Test
    void nomeEmBrancoVira422() throws Exception {
        importar("   ", null, csv(CSV_DUAS_SEMANAS)).andExpect(status().isUnprocessableContent());
    }

    @Test
    void toleranciaAcimaDe100Vira422() throws Exception {
        importar("Brown-Lite", "101", csv(CSV_DUAS_SEMANAS)).andExpect(status().isUnprocessableContent());
    }

    @Test
    void toleranciaNaoNumericaVira400() throws Exception {
        importar("Brown-Lite", "abc", csv(CSV_DUAS_SEMANAS)).andExpect(status().isBadRequest());
    }

    @Test
    void semOArquivoVira400() throws Exception {
        mvc.perform(multipart(ROTA, empresaId).param("nome", "Brown-Lite"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void semONomeVira400() throws Exception {
        mvc.perform(multipart(ROTA, empresaId).file(csv(CSV_DUAS_SEMANAS)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void corpoJsonVira415() throws Exception {
        mvc.perform(post(ROTA, empresaId).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private ResultActions importar(String nome, String tolerancia, MockMultipartFile arquivo) throws Exception {
        var requisicao = multipart(ROTA, empresaId).file(arquivo).param("nome", nome);
        if (tolerancia != null) {
            requisicao.param("toleranciaPercentual", tolerancia);
        }
        return mvc.perform(requisicao);
    }

    private static MockMultipartFile csv(String conteudo) {
        return new MockMultipartFile("arquivo", "standard.csv", "text/csv",
                conteudo.getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile fixtureLohmann() throws IOException {
        try (InputStream csv = getClass().getResourceAsStream("/standards/lohmann_brown_lite.csv")) {
            return new MockMultipartFile("arquivo", "standard.csv", "text/csv", csv.readAllBytes());
        }
    }
}
