package com.pedromolon.granjaapi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class MigrationV4Tests {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void trocaAConstraintUnicaPeloIndice() {
        assertThat(jdbc.queryForList("""
                SELECT conname FROM pg_constraint
                WHERE conrelid = 'tb_standard'::regclass AND contype = 'u'
                """, String.class)).isEmpty();
        assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'tb_standard'",
                String.class)).contains("ux_standard_empresa_nome");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Brown-Lite", "  BROWN-lite "})
    void rejeitaNomeRepetidoNaMesmaEmpresa(String repetido) {
        Long empresaId = inserirEmpresa("Lohmann");
        inserirStandard(empresaId, "Brown-Lite", null);

        assertViolacao(() -> inserirStandard(empresaId, repetido, null), "ux_standard_empresa_nome");
    }

    @Test
    void aceitaMesmoNomeEmEmpresasDiferentes() {
        inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite", null);
        inserirStandard(inserirEmpresa("Hy-Line"), "Brown-Lite", null);

        assertThat(contarStandards()).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejeitaNomeEmBranco(String nome) {
        Long empresaId = inserirEmpresa("Lohmann");

        assertViolacao(() -> inserirStandard(empresaId, nome, null), "ck_standard_nome_nao_vazio");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "5", "100"})
    void aceitaToleranciaAte100OuNula(BigDecimal tolerancia) {
        inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite", tolerancia);

        assertThat(contarStandards()).isOne();
    }

    @Test
    void rejeitaToleranciaAcimaDe100() {
        Long empresaId = inserirEmpresa("Lohmann");

        assertViolacao(() -> inserirStandard(empresaId, "Brown-Lite", new BigDecimal("100.01")),
                "ck_standard_tolerancia_maxima");
    }

    private Long inserirEmpresa(String nome) {
        return jdbc.queryForObject("INSERT INTO tb_empresa (nome) VALUES (?) RETURNING id", Long.class, nome);
    }

    private void inserirStandard(Long empresaId, String nome, BigDecimal tolerancia) {
        jdbc.update("INSERT INTO tb_standard (empresa_id, nome, tolerancia_percentual) VALUES (?, ?, ?)",
                empresaId, nome, tolerancia);
    }

    private Integer contarStandards() {
        return jdbc.queryForObject("SELECT count(*) FROM tb_standard", Integer.class);
    }

    private void assertViolacao(Runnable instrucao, String constraint) {
        assertThatThrownBy(instrucao::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
