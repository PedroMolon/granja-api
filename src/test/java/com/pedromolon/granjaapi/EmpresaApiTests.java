package com.pedromolon.granjaapi;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class EmpresaApiTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void limparTabelas() {
        // ordem das FKs: filhas antes das mães
        jdbc.execute("DELETE FROM tb_mortalidade");
        jdbc.execute("DELETE FROM tb_pesagem");
        jdbc.execute("DELETE FROM tb_lote");
        jdbc.execute("DELETE FROM tb_metrica");
        jdbc.execute("DELETE FROM tb_standard");
        jdbc.execute("DELETE FROM tb_empresa");
    }

    @Test
    void criaEmpresa() throws Exception {
        criar("{\"nome\":\"Lohmann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nome").value("Lohmann"));
    }

    @Test
    void listaEmpresasOrdenadas() throws Exception {
        criar("{\"nome\":\"Lohmann\"}");
        criar("{\"nome\":\"Hy-Line\"}");

        mvc.perform(get("/empresas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nome").value("Hy-Line"))
                .andExpect(jsonPath("$[1].nome").value("Lohmann"));
    }

    @Test
    void nomeRepetidoVira422() throws Exception {
        criar("{\"nome\":\"Lohmann\"}");

        criar("{\"nome\":\"Lohmann\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Já existe uma empresa com esse nome"));
    }

    @Test
    void nomeEmBrancoVira422() throws Exception {
        criar("{\"nome\":\"  \"}").andExpect(status().isUnprocessableContent());
    }

    @Test
    void jsonMalformadoVira400() throws Exception {
        criar("{\"nome\":")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void contentTypeNaoSuportadoVira415() throws Exception {
        mvc.perform(post("/empresas").contentType(MediaType.TEXT_PLAIN).content("Lohmann"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private ResultActions criar(String json) throws Exception {
        return mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
