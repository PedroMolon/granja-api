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
class PesagemApiTests {

    private static final String ROTA = "/lotes/{loteId}/pesagens";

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
    void criaPesagem() throws Exception {
        criar(loteId, "2026-12-01", "125.5")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.loteId").value(loteId))
                .andExpect(jsonPath("$.pesoMedioG").value(125.5))
                .andExpect(jsonPath("$.data").value("2026-12-01"));
    }

    @Test
    void dataForaDoFormatoIsoVira400() throws Exception {
        criar(loteId, "01/12/2026", "100")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void pesoEmTextoVira400() throws Exception {
        criar(loteId, "2026-12-01", "\"abc\"").andExpect(status().isBadRequest());
    }

    @Test
    void regraVioladaVira422() throws Exception {
        criar(loteId, "2026-12-01", "0")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void loteInexistenteVira404() throws Exception {
        criar(999L, "2026-12-01", "100")
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Lote não encontrado"));
    }

    @Test
    void listaOrdenada() throws Exception {
        criar(loteId, "2026-12-01", "125");
        criar(loteId, "2026-11-08", "75");

        mvc.perform(get(ROTA, loteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].data").value("2026-11-08"))
                .andExpect(jsonPath("$[1].data").value("2026-12-01"));
    }

    @Test
    void excluiPesagem() throws Exception {
        criar(loteId, "2026-12-01", "100").andExpect(status().isCreated());
        Long id = jdbc.queryForObject("SELECT id FROM tb_pesagem", Long.class);

        mvc.perform(delete(ROTA + "/{id}", loteId, id)).andExpect(status().isNoContent());

        mvc.perform(get(ROTA, loteId)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void excluirPesagemInexistenteVira404() throws Exception {
        mvc.perform(delete(ROTA + "/{id}", loteId, 999))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Pesagem não encontrada"));
    }

    private ResultActions criar(Long lote, String data, String pesoJson) throws Exception {
        return mvc.perform(post(ROTA, lote)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"data\":\"%s\",\"pesoMedioG\":%s}".formatted(data, pesoJson)));
    }
}
