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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import({TestcontainersConfiguration.class, ApiAutenticada.class})
@SpringBootTest
@AutoConfigureMockMvc
class RelatorioLoteApiTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    private LocalDate hoje;
    private LocalDate alojamento;
    private Long standardId;

    @BeforeEach
    void prepararBanco() {
        limparBanco();
        hoje = LocalDate.now(clock);
        alojamento = hoje.minusDays(15); // hoje cai na semana 3
        Long empresaId = jdbc.queryForObject(
                "INSERT INTO tb_empresa (nome) VALUES ('Lohmann') RETURNING id", Long.class);
        standardId = jdbc.queryForObject(
                "INSERT INTO tb_standard (empresa_id, nome) VALUES (?, 'Brown-Lite') RETURNING id",
                Long.class, empresaId);
    }

    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void devolveORelatorio() throws Exception {
        metricas(5);
        Long loteId = lote(alojamento);
        pesagem(loteId, alojamento, "100", null);

        mvc.perform(get("/lotes/{id}/relatorio", loteId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.codigo").value("L-01"))
                .andExpect(jsonPath("$.standardNome").value("Brown-Lite"))
                .andExpect(jsonPath("$.dataReferencia").value(hoje.toString()))
                .andExpect(jsonPath("$.semanas.length()").value(3))
                .andExpect(jsonPath("$.semanas[0].status").value("DENTRO"))
                .andExpect(jsonPath("$.semanas[1].pesoRealG").value(nullValue()))
                .andExpect(jsonPath("$.semanas[2].emAndamento").value(true));
    }

    @Test
    void loteInexistenteVira404() throws Exception {
        mvc.perform(get("/lotes/{id}/relatorio", 999))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Lote não encontrado"));
    }

    private void metricas(int semanas) {
        for (int semana = 1; semana <= semanas; semana++) {
            metrica(semana, String.valueOf(100 * semana), null, null);
        }
    }

    private void metrica(int semana, String esperado, String minimo, String maximo) {
        jdbc.update("""
                INSERT INTO tb_metrica (standard_id, semana, peso_esperado_g, peso_min_g, peso_max_g)
                VALUES (?, ?, ?, ?, ?)
                """, standardId, semana, decimal(esperado),
                minimo == null ? null : decimal(minimo), maximo == null ? null : decimal(maximo));
    }

    private Long lote(LocalDate dataAlojamento) {
        return jdbc.queryForObject("""
                INSERT INTO tb_lote (standard_id, codigo, data_alojamento, quantidade_inicial, status)
                VALUES (?, 'L-01', ?, 1000, 'ATIVO') RETURNING id
                """, Long.class, standardId, dataAlojamento);
    }

    private void pesagem(Long loteId, LocalDate data, String peso, Integer amostra) {
        jdbc.update("INSERT INTO tb_pesagem (lote_id, data, peso_medio_g, tamanho_amostra) VALUES (?, ?, ?, ?)",
                loteId, data, decimal(peso), amostra);
    }

    private void mortalidade(Long loteId, LocalDate data, int quantidade) {
        jdbc.update("INSERT INTO tb_mortalidade (lote_id, data, quantidade) VALUES (?, ?, ?)",
                loteId, data, quantidade);
    }

    private static BigDecimal decimal(String valor) {
        return new BigDecimal(valor);
    }
}
