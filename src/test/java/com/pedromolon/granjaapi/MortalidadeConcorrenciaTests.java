package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.Empresa;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.lote.LoteRequest;
import com.pedromolon.granjaapi.lote.LoteService;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRequest;
import com.pedromolon.granjaapi.mortalidade.MortalidadeService;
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
import java.util.concurrent.Callable;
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
class MortalidadeConcorrenciaTests {

    private static final LocalDate ALOJAMENTO = LocalDate.of(2026, 1, 5);

    @Autowired
    private LoteService service;

    @Autowired
    private MortalidadeService mortalidades;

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
    void doisLancamentosSimultaneosNaoEstouramOAcumulado() throws InterruptedException, TimeoutException {
        var request = new MortalidadeRequest(ALOJAMENTO.plusDays(5), 600, null);

        disputar(() -> mortalidades.criar(loteId, request), () -> mortalidades.criar(loteId, request));

        assertThat(jdbc.queryForObject("SELECT sum(quantidade) FROM tb_mortalidade", Integer.class))
                .isEqualTo(600);
    }

    @RepeatedTest(5)
    void finalizacaoEMortalidadePosteriorNuncaVencemJuntas() throws InterruptedException, TimeoutException {
        disputar(
                () -> service.finalizar(loteId, ALOJAMENTO),
                () -> mortalidades.criar(loteId, new MortalidadeRequest(ALOJAMENTO.plusDays(5), 1, null)));

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM tb_mortalidade m JOIN tb_lote l ON l.id = m.lote_id
                WHERE l.status = 'FINALIZADO' AND m.data > l.data_finalizacao
                """, Integer.class)).isZero();
    }

    /** Larga as duas ações juntas e exige que exatamente uma vença e a outra viole uma regra. */
    private void disputar(Callable<Object> primeira, Callable<Object> segunda)
            throws InterruptedException, TimeoutException {
        var largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Object>> acoes = List.of(primeira, segunda);
            List<Future<Object>> tentativas = new ArrayList<>();
            for (Callable<Object> acao : acoes) {
                tentativas.add(executor.submit(() -> {
                    largada.await();
                    return acao.call();
                }));
            }
            largada.countDown();

            int sucessos = 0;
            List<Throwable> falhas = new ArrayList<>();
            for (Future<Object> tentativa : tentativas) {
                try {
                    tentativa.get(30, TimeUnit.SECONDS);
                    sucessos++;
                } catch (ExecutionException e) {
                    falhas.add(e.getCause());
                }
            }

            assertThat(sucessos).isOne();
            assertThat(falhas).singleElement().isInstanceOf(RegraDeNegocioException.class);
        } finally {
            executor.shutdownNow();
        }
    }
}
