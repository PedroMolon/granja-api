package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.standard.StandardResponse;
import com.pedromolon.granjaapi.standard.StandardService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Sem @Transactional na classe: garante que o DTO é montado dentro da transação do service. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StandardServiceTests {

    @Autowired
    private StandardService service;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void limparTabelas() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void semStandardsDevolveListaVazia() {
        assertThat(service.listar()).isEmpty();
    }

    @Test
    void listaComAEmpresaOrdenadoPorEmpresaENome() {
        Long lohmann = empresa("Lohmann");
        Long hyLine = empresa("Hy-Line");
        Long lsl = standard(lohmann, "LSL");
        Long brown = standard(lohmann, "Brown Lite");
        Long w36 = standard(hyLine, "W-36");

        assertThat(service.listar())
                .extracting(StandardResponse::id, StandardResponse::empresaId,
                        StandardResponse::empresaNome, StandardResponse::nome)
                .containsExactly(
                        tuple(w36, hyLine, "Hy-Line", "W-36"),
                        tuple(brown, lohmann, "Lohmann", "Brown Lite"),
                        tuple(lsl, lohmann, "Lohmann", "LSL"));
    }

    private Long empresa(String nome) {
        return jdbc.queryForObject("INSERT INTO tb_empresa (nome) VALUES (?) RETURNING id", Long.class, nome);
    }

    private Long standard(Long empresaId, String nome) {
        return jdbc.queryForObject("INSERT INTO tb_standard (empresa_id, nome) VALUES (?, ?) RETURNING id",
                Long.class, empresaId, nome);
    }
}
