package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteResponse;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.standard.Standard;
import com.pedromolon.granjaapi.standard.StandardRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;

/** Sem @Transactional: cada thread precisa da própria transação, com commit real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LoteFinalizacaoConcorrenciaTests {

    private static final LocalDate ALOJAMENTO = LocalDate.of(2026, 1, 5);

    @Autowired
    private LoteService service;

    @Autowired
    private EmpresaRepository empresas;

    @Autowired
    private StandardRepository standards;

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
        Long standardId = standards.save(standard).getId();
        loteId = service.criar(new LoteRequest(standardId, "L-01", ALOJAMENTO, 1000, null, null)).id();
    }

    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @RepeatedTest(5)
    void apenasUmaFinalizacaoSimultaneaVence() throws InterruptedException, TimeoutException {
        var largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<LoteResponse>> tentativas = new ArrayList<>();
            for (LocalDate data : List.of(ALOJAMENTO.plusDays(10), ALOJAMENTO.plusDays(20))) {
                tentativas.add(executor.submit(() -> {
                    largada.await();
                    return service.finalizar(loteId, data);
                }));
            }
            largada.countDown();

            List<LoteResponse> vencedoras = new ArrayList<>();
            List<Throwable> falhas = new ArrayList<>();
            for (Future<LoteResponse> tentativa : tentativas) {
                try {
                    vencedoras.add(tentativa.get(30, TimeUnit.SECONDS));
                } catch (ExecutionException e) {
                    falhas.add(e.getCause());
                }
            }

            assertThat(vencedoras).hasSize(1);
            assertThat(falhas).singleElement()
                    .satisfies(falha -> assertThat(falha)
                            .isInstanceOf(RegraDeNegocioException.class)
                            .hasMessage("O lote já está finalizado"));
            assertThat(jdbc.queryForObject("SELECT data_finalizacao FROM tb_lote WHERE id = ?",
                    LocalDate.class, loteId)).isEqualTo(vencedoras.getFirst().dataFinalizacao());
        } finally {
            executor.shutdownNow();
        }
    }
}
