package com.pedromolon.granjaapi;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class MigrationV5Tests {

    @Autowired
    private JdbcTemplate jdbc;

    @ParameterizedTest
    @ValueSource(strings = {"Lohmann", "  LOHMANN "})
    void rejeitaNomeDeEmpresaRepetido(String repetido) {
        inserirEmpresa("Lohmann");

        assertViolacao(() -> inserirEmpresa(repetido), "ux_empresa_nome");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejeitaNomeDeEmpresaEmBranco(String nome) {
        assertViolacao(() -> inserirEmpresa(nome), "ck_empresa_nome_nao_vazio");
    }

    private void inserirEmpresa(String nome) {
        jdbc.update("INSERT INTO tb_empresa (nome) VALUES (?)", nome);
    }

    private void assertViolacao(Runnable instrucao, String constraint) {
        assertThatThrownBy(instrucao::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
