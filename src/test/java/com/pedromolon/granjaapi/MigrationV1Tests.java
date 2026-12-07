package com.pedromolon.granjaapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class MigrationV1Tests {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void metricaAceitaSomenteSemanaEPesoEsperado() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        jdbc.update("INSERT INTO tb_metrica (standard_id, semana, peso_esperado_g) VALUES (?, 1, 75)", standardId);

        var metrica = jdbc.queryForMap("SELECT * FROM tb_metrica WHERE standard_id = ?", standardId);
        assertThat(metrica)
                .containsEntry("peso_min_g", null)
                .containsEntry("peso_max_g", null)
                .containsEntry("energia_kj_ave_dia", null)
                .containsEntry("consumo_g_ave_dia", null)
                .containsEntry("consumo_acumulado_g", null);
    }

    @Test
    void rejeitaPesoMinimoSemMaximo() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        assertViolacao(() -> inserirMetrica(standardId, 5, 360, 347, null), "ck_metrica_faixa_completa");
    }

    @Test
    void rejeitaPesoEsperadoForaDaFaixa() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        assertViolacao(() -> inserirMetrica(standardId, 5, 400, 347, 373), "ck_metrica_esperado_na_faixa");
    }

    @Test
    void rejeitaSemanaZero() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        assertViolacao(() -> inserirMetrica(standardId, 0, 360, null, null), "tb_metrica_semana_check");
    }

    @Test
    void rejeitaSemanaDuplicadaNoMesmoStandard() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");
        inserirMetrica(standardId, 5, 360, null, null);

        assertViolacao(() -> inserirMetrica(standardId, 5, 361, null, null), "tb_metrica_standard_id_semana_key");
    }

    @Test
    void rejeitaEmpresaComNomeDuplicado() {
        inserirEmpresa("Lohmann");

        assertViolacao(() -> inserirEmpresa("Lohmann"), "tb_empresa_nome_key");
    }

    @Test
    void rejeitaStandardDuplicadoNaMesmaEmpresa() {
        Long empresaId = inserirEmpresa("Lohmann");
        inserirStandard(empresaId, "Brown-Lite");

        assertViolacao(() -> inserirStandard(empresaId, "Brown-Lite"), "ux_standard_empresa_nome");
    }

    @Test
    void apagarStandardApagaAsMetricas() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");
        inserirMetrica(standardId, 5, 360, 347, 373);

        jdbc.update("DELETE FROM tb_standard WHERE id = ?", standardId);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM tb_metrica WHERE standard_id = ?",
                Integer.class, standardId)).isZero();
    }

    @Test
    void naoApagaEmpresaQueTemStandard() {
        Long empresaId = inserirEmpresa("Lohmann");
        inserirStandard(empresaId, "Brown-Lite");

        assertViolacao(() -> jdbc.update("DELETE FROM tb_empresa WHERE id = ?", empresaId),
                "tb_standard_empresa_id_fkey");
    }

    @Test
    void rejeitaPesoMinimoZero() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        assertViolacao(() -> inserirMetrica(standardId, 5, 360, 0, 373), "ck_metrica_peso_min_positivo");
    }

    @Test
    void rejeitaEnergiaNegativa() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        assertViolacao(() -> inserirConsumo(standardId, -1, 0, 0), "ck_metrica_energia_nao_negativa");
    }

    @Test
    void rejeitaConsumoDiarioNegativo() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        assertViolacao(() -> inserirConsumo(standardId, 0, -1, 0), "ck_metrica_consumo_nao_negativo");
    }

    @Test
    void rejeitaConsumoAcumuladoNegativo() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        assertViolacao(() -> inserirConsumo(standardId, 0, 0, -1), "ck_metrica_acumulado_nao_negativo");
    }

    @Test
    void aceitaEnergiaEConsumoZero() {
        Long standardId = inserirStandard(inserirEmpresa("Lohmann"), "Brown-Lite");

        inserirConsumo(standardId, 0, 0, 0);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM tb_metrica WHERE standard_id = ?",
                Integer.class, standardId)).isOne();
    }

    private Long inserirEmpresa(String nome) {
        return jdbc.queryForObject("INSERT INTO tb_empresa (nome) VALUES (?) RETURNING id", Long.class, nome);
    }

    private Long inserirStandard(Long empresaId, String nome) {
        return jdbc.queryForObject("INSERT INTO tb_standard (empresa_id, nome) VALUES (?, ?) RETURNING id",
                Long.class, empresaId, nome);
    }

    private void inserirMetrica(Long standardId, int semana, Integer esperado, Integer min, Integer max) {
        jdbc.update("""
                INSERT INTO tb_metrica (standard_id, semana, peso_esperado_g, peso_min_g, peso_max_g)
                VALUES (?, ?, ?, ?, ?)
                """, standardId, semana, esperado, min, max);
    }

    private void inserirConsumo(Long standardId, int energia, int consumo, int acumulado) {
        jdbc.update("""
                INSERT INTO tb_metrica (standard_id, semana, peso_esperado_g,
                    energia_kj_ave_dia, consumo_g_ave_dia, consumo_acumulado_g)
                VALUES (?, 1, 75, ?, ?, ?)
                """, standardId, energia, consumo, acumulado);
    }

    private void assertViolacao(Runnable instrucao, String constraint) {
        assertThatThrownBy(instrucao::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
