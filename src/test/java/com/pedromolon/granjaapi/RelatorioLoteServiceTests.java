package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.lote.RelatorioLoteResponse;
import com.pedromolon.granjaapi.lote.RelatorioLoteService;
import com.pedromolon.granjaapi.lote.SemanaRelatorioResponse;
import com.pedromolon.granjaapi.lote.StatusLote;
import com.pedromolon.granjaapi.lote.calculo.StatusPeso;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sem @Transactional: o service abre a própria transação sobre dados já commitados. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RelatorioLoteServiceTests {

    @Autowired
    private RelatorioLoteService service;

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
    void loteAtivoVaiAteASemanaCorrente() {
        metricas(5);
        Long loteId = lote(alojamento);

        var relatorio = service.gerar(loteId);

        assertThat(relatorio).isEqualTo(new RelatorioLoteResponse(loteId, "L-01", standardId, "Brown-Lite",
                StatusLote.ATIVO, alojamento, null, hoje, 1000, relatorio.semanas()));
        assertThat(relatorio.semanas()).extracting(SemanaRelatorioResponse::semana).containsExactly(1, 2, 3);
        assertThat(relatorio.semanas()).extracting(SemanaRelatorioResponse::emAndamento)
                .containsExactly(false, false, true);
    }

    @Test
    void calculaPesoMedioDiferencaEMortalidadeAcumulada() {
        metrica(1, "120", null, null);
        metrica(2, "200", null, null);
        metrica(3, "300", null, null);
        Long loteId = lote(alojamento);
        pesagem(loteId, alojamento.plusDays(2), "100", 10);
        pesagem(loteId, alojamento.plusDays(6), "130", 30);
        mortalidade(loteId, alojamento.plusDays(1), 10);
        mortalidade(loteId, alojamento.plusDays(8), 15);
        mortalidade(loteId, alojamento.plusDays(14), 5);

        var semanas = service.gerar(loteId).semanas();

        assertThat(semanas.get(0)).isEqualTo(new SemanaRelatorioResponse(1, decimal("122.50"), decimal("120.00"),
                decimal("114.00"), decimal("126.00"), decimal("2.50"), decimal("2.08"), StatusPeso.DENTRO,
                990, decimal("1.00"), false));
        assertThat(semanas.get(1).status()).isEqualTo(StatusPeso.SEM_PESAGEM);
        assertThat(semanas.get(1).pesoRealG()).isNull();
        assertThat(semanas.get(1).diferencaG()).isNull();
        assertThat(semanas.get(1).diferencaPercentual()).isNull();
        assertThat(semanas).extracting(SemanaRelatorioResponse::avesVivas).containsExactly(990, 975, 970);
        assertThat(semanas).extracting(SemanaRelatorioResponse::mortalidadeAcumuladaPercentual)
                .containsExactly(decimal("1.00"), decimal("2.50"), decimal("3.00"));
    }

    @Test
    void classificaAbaixoDentroEAcima() {
        for (int semana = 1; semana <= 3; semana++) {
            metrica(semana, "100", "90", "110");
        }
        Long loteId = lote(alojamento);
        pesagem(loteId, alojamento, "89.99", null);
        pesagem(loteId, alojamento.plusDays(7), "100", null);
        pesagem(loteId, alojamento.plusDays(14), "110.01", null);

        assertThat(service.gerar(loteId).semanas()).extracting(SemanaRelatorioResponse::status)
                .containsExactly(StatusPeso.ABAIXO, StatusPeso.DENTRO, StatusPeso.ACIMA);
    }

    @Test
    void limitesDaFaixaContamComoDentro() {
        metrica(1, "100", "90", "110");
        metrica(2, "100", "90", "110");
        Long loteId = lote(alojamento);
        pesagem(loteId, alojamento, "90", null);
        pesagem(loteId, alojamento.plusDays(7), "110", null);

        assertThat(service.gerar(loteId).semanas()).extracting(SemanaRelatorioResponse::status)
                .containsExactly(StatusPeso.DENTRO, StatusPeso.DENTRO);
    }

    @Test
    void usaAFaixaDoManualOuAToleranciaDoStandard() {
        jdbc.update("UPDATE tb_standard SET tolerancia_percentual = 10 WHERE id = ?", standardId);
        metrica(1, "100", "97", "104");
        metrica(2, "200", null, null);

        var semanas = service.gerar(lote(alojamento)).semanas();

        assertThat(semanas).extracting(SemanaRelatorioResponse::pesoMinG)
                .containsExactly(decimal("97.00"), decimal("180.00"));
        assertThat(semanas).extracting(SemanaRelatorioResponse::pesoMaxG)
                .containsExactly(decimal("104.00"), decimal("220.00"));
    }

    @Test
    void standardSemToleranciaUsaCincoPorCento() {
        metrica(1, "200", null, null);

        var semana = service.gerar(lote(alojamento)).semanas().getFirst();

        assertThat(semana.pesoMinG()).isEqualTo(decimal("190.00"));
        assertThat(semana.pesoMaxG()).isEqualTo(decimal("210.00"));
    }

    @Test
    void loteFinalizadoParaNaSemanaDaFinalizacao() {
        metricas(10);
        LocalDate inicio = hoje.minusDays(60);
        LocalDate fim = inicio.plusDays(10);
        Long loteId = lote(inicio);
        jdbc.update("UPDATE tb_lote SET status = 'FINALIZADO', data_finalizacao = ? WHERE id = ?", fim, loteId);

        var relatorio = service.gerar(loteId);

        assertThat(relatorio.status()).isEqualTo(StatusLote.FINALIZADO);
        assertThat(relatorio.dataFinalizacao()).isEqualTo(fim);
        assertThat(relatorio.dataReferencia()).isEqualTo(fim);
        assertThat(relatorio.semanas()).extracting(SemanaRelatorioResponse::semana).containsExactly(1, 2);
        assertThat(relatorio.semanas()).noneMatch(SemanaRelatorioResponse::emAndamento);
    }

    @Test
    void limitaAoStandardSemMarcarSemanaEmAndamento() {
        metricas(2);

        var semanas = service.gerar(lote(alojamento)).semanas();

        assertThat(semanas).extracting(SemanaRelatorioResponse::semana).containsExactly(1, 2);
        assertThat(semanas).noneMatch(SemanaRelatorioResponse::emAndamento);
    }

    @Test
    void standardSemMetricasGeraRelatorioVazio() {
        assertThat(service.gerar(lote(alojamento)).semanas()).isEmpty();
    }

    @Test
    void loteAlojadoHojeTemUmaSemanaEmAndamento() {
        metricas(5);

        assertThat(service.gerar(lote(hoje)).semanas()).singleElement().satisfies(semana -> {
            assertThat(semana.semana()).isOne();
            assertThat(semana.emAndamento()).isTrue();
        });
    }

    @Test
    void reimportarOStandardMudaOProximoRelatorio() {
        metrica(1, "100", null, null);
        Long loteId = lote(alojamento);
        assertThat(service.gerar(loteId).semanas().getFirst().pesoEsperadoG()).isEqualTo(decimal("100.00"));

        jdbc.update("UPDATE tb_metrica SET peso_esperado_g = 150 WHERE standard_id = ?", standardId);

        assertThat(service.gerar(loteId).semanas().getFirst().pesoEsperadoG()).isEqualTo(decimal("150.00"));
    }

    @Test
    void loteInexistente() {
        assertThatThrownBy(() -> service.gerar(999L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Lote não encontrado");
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
