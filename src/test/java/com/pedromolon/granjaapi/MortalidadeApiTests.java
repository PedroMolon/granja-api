package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.lote.Lote;
import com.pedromolon.granjaapi.lote.LoteRepository;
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

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import({TestcontainersConfiguration.class, ApiAutenticada.class})
@SpringBootTest
@AutoConfigureMockMvc
class MortalidadeApiTests {

    private static final String ROTA = "/lotes/{loteId}/mortalidades";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EmpresaRepository empresas;

    @Autowired
    private StandardRepository standards;

    @Autowired
    private LoteRepository lotes;

    @Autowired
    private JdbcTemplate jdbc;

    private Long loteId;

    @BeforeEach
    void prepararBanco() {
        limparBanco();
        var empresa = new Empresa();
        empresa.setNome("Lohmann");
        var standard = new Standard();
        standard.setEmpresa(empresas.save(empresa));
        standard.setNome("Brown-Lite");
        var lote = new Lote();
        lote.setStandard(standards.save(standard));
        lote.setCodigo("L-01");
        lote.setDataAlojamento(LocalDate.of(2026, 11, 1));
        lote.setQuantidadeInicial(1000);
        loteId = lotes.save(lote).getId();
    }

    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void criaRegistro() throws Exception {
        criar(loteId, "2026-12-01", "12")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.loteId").value(loteId))
                .andExpect(jsonPath("$.quantidade").value(12))
                .andExpect(jsonPath("$.data").value("2026-12-01"));
    }

    @Test
    void dataForaDoFormatoIsoVira400() throws Exception {
        criar(loteId, "01/12/2026", "1")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void quantidadeEmTextoVira400() throws Exception {
        criar(loteId, "2026-12-01", "\"abc\"").andExpect(status().isBadRequest());
    }

    @Test
    void regraVioladaVira422() throws Exception {
        criar(loteId, "2026-12-01", "0")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void acumuladoEstouradoVira422() throws Exception {
        criar(loteId, "2026-12-01", "600").andExpect(status().isCreated());

        criar(loteId, "2026-12-01", "401")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail")
                        .value("A mortalidade acumulada não pode passar da quantidade inicial do lote"));
    }

    @Test
    void loteInexistenteVira404() throws Exception {
        criar(999L, "2026-12-01", "1")
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Lote não encontrado"));
    }

    @Test
    void listaOrdenada() throws Exception {
        criar(loteId, "2026-12-01", "2");
        criar(loteId, "2026-11-08", "1");

        mvc.perform(get(ROTA, loteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].data").value("2026-11-08"))
                .andExpect(jsonPath("$[1].data").value("2026-12-01"));
    }

    @Test
    void excluiRegistro() throws Exception {
        criar(loteId, "2026-12-01", "1").andExpect(status().isCreated());
        Long id = jdbc.queryForObject("SELECT id FROM tb_mortalidade", Long.class);

        mvc.perform(delete(ROTA + "/{id}", loteId, id)).andExpect(status().isNoContent());

        mvc.perform(get(ROTA, loteId)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void excluirRegistroInexistenteVira404() throws Exception {
        mvc.perform(delete(ROTA + "/{id}", loteId, 999))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Registro de mortalidade não encontrado"));
    }

    private ResultActions criar(Long lote, String data, String quantidadeJson) throws Exception {
        return mvc.perform(post(ROTA, lote)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"data\":\"%s\",\"quantidade\":%s}".formatted(data, quantidadeJson)));
    }
}
