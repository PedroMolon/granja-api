package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.standard.Standard;
import com.pedromolon.granjaapi.standard.StandardRepository;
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
class LoteApiTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EmpresaRepository empresas;

    @Autowired
    private StandardRepository standards;

    @Autowired
    private JdbcTemplate jdbc;

    private Long standardId;

    @BeforeEach
    void prepararBanco() {
        limparBanco();
        var empresa = new Empresa();
        empresa.setNome("Lohmann");
        var standard = new Standard();
        standard.setEmpresa(empresas.save(empresa));
        standard.setNome("Brown-Lite");
        standardId = standards.save(standard).getId();
    }

    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void criaLote() throws Exception {
        criar(standardId, "L-01", "2026-12-01")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("ATIVO"))
                .andExpect(jsonPath("$.standardNome").value("Brown-Lite"))
                .andExpect(jsonPath("$.dataAlojamento").value("2026-12-01"));
    }

    @Test
    void dataForaDoFormatoIsoVira400() throws Exception {
        criar(standardId, "L-01", "01/12/2026")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void codigoDuplicadoVira422() throws Exception {
        criar(standardId, "L-01", "2026-12-01");

        criar(standardId, "L-01", "2026-12-01").andExpect(status().isUnprocessableContent());
    }

    @Test
    void standardInexistenteVira404() throws Exception {
        criar(standardId + 999, "L-01", "2026-12-01")
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void listaOrdenadaEFiltradaPorStatus() throws Exception {
        criar(standardId, "ANTIGO", "2026-11-01");
        criar(standardId, "NOVO", "2026-12-01");
        jdbc.update("UPDATE tb_lote SET status = 'FINALIZADO', data_finalizacao = data_alojamento "
                + "WHERE codigo = 'NOVO'");

        mvc.perform(get("/lotes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].codigo").value("NOVO"))
                .andExpect(jsonPath("$[1].codigo").value("ANTIGO"));
        mvc.perform(get("/lotes").param("status", "ATIVO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigo").value("ANTIGO"));
    }

    @Test
    void statusInvalidoVira400() throws Exception {
        mvc.perform(get("/lotes").param("status", "XYZ")).andExpect(status().isBadRequest());
    }

    @Test
    void buscaPorId() throws Exception {
        criar(standardId, "L-01", "2026-12-01");
        Long id = jdbc.queryForObject("SELECT id FROM tb_lote", Long.class);

        mvc.perform(get("/lotes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("L-01"))
                .andExpect(jsonPath("$.standardNome").value("Brown-Lite"));
    }

    @Test
    void idInexistenteVira404() throws Exception {
        mvc.perform(get("/lotes/{id}", 999))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Lote não encontrado"));
    }

    private ResultActions criar(Long standard, String codigo, String data) throws Exception {
        String json = """
                {"standardId":%d,"codigo":"%s","dataAlojamento":"%s","quantidadeInicial":1000}
                """.formatted(standard, codigo, data);
        return mvc.perform(post("/lotes").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
