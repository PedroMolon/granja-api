package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.EmpresaResponse;
import com.pedromolon.granjaapi.empresa.EmpresaService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sem @Transactional na classe: o teste confere o commit real e por isso limpa as tabelas. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class EmpresaServiceTests {

    @Autowired
    private EmpresaService service;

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
    void criaEDevolveIdENome() {
        var criada = service.criar("Lohmann");

        assertThat(criada.id()).isNotNull();
        assertThat(criada.nome()).isEqualTo("Lohmann");
        assertThat(nomeGravado(criada.id())).isEqualTo("Lohmann");
    }

    @Test
    void gravaONomeSemEspacosNasPontas() {
        var criada = service.criar("  Lohmann  ");

        assertThat(criada.nome()).isEqualTo("Lohmann");
        assertThat(nomeGravado(criada.id())).isEqualTo("Lohmann");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\t\n"})
    void rejeitaNomeEmBranco(String nome) {
        assertThatThrownBy(() -> service.criar(nome))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome da empresa é obrigatório");
        assertThat(total()).isZero();
    }

    @Test
    void rejeitaNomeCom121Caracteres() {
        assertThatThrownBy(() -> service.criar("a".repeat(121)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome da empresa deve ter no máximo 120 caracteres");
        assertThat(total()).isZero();
    }

    @Test
    void aceitaNomeCom120Caracteres() {
        assertThat(service.criar("a".repeat(120)).nome()).hasSize(120);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Lohmann", "LOHMANN", "  lohmann "})
    void rejeitaNomeDuplicado(String repetido) {
        service.criar("Lohmann");

        assertThatThrownBy(() -> service.criar(repetido))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe uma empresa com esse nome");
        assertThat(total()).isOne();
    }

    @Test
    void listaOrdenadoPorNome() {
        service.criar("Lohmann");
        service.criar("Hy-Line");
        service.criar("Novogen");

        assertThat(service.listar()).extracting(EmpresaResponse::nome)
                .containsExactly("Hy-Line", "Lohmann", "Novogen");
    }

    private String nomeGravado(Long id) {
        return jdbc.queryForObject("SELECT nome FROM tb_empresa WHERE id = ?", String.class, id);
    }

    private Integer total() {
        return jdbc.queryForObject("SELECT count(*) FROM tb_empresa", Integer.class);
    }
}
