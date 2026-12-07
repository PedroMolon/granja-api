package com.pedromolon.granjaapi.lote;

import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.lote.calculo.CalculoLote;
import com.pedromolon.granjaapi.lote.calculo.LoteDados;
import com.pedromolon.granjaapi.lote.calculo.MetricaDados;
import com.pedromolon.granjaapi.lote.calculo.MortalidadeDados;
import com.pedromolon.granjaapi.lote.calculo.PesagemDados;
import com.pedromolon.granjaapi.lote.calculo.SemanaRelatorio;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRepository;
import com.pedromolon.granjaapi.pesagem.PesagemRepository;
import com.pedromolon.granjaapi.standard.MetricaRepository;
import com.pedromolon.granjaapi.standard.Standard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class RelatorioLoteService {

    private final LoteRepository lotes;
    private final MetricaRepository metricas;
    private final PesagemRepository pesagens;
    private final MortalidadeRepository mortalidades;
    private final Clock clock;

    /**
     * Não trava nem grava nada. REPEATABLE_READ faz todas as consultas enxergarem o mesmo instante do
     * banco, mesmo com lançamentos ou reimportação acontecendo ao mesmo tempo.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public RelatorioLoteResponse gerar(Long loteId) {
        Lote lote = lotes.findById(loteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lote não encontrado"));
        Standard standard = lote.getStandard();
        boolean ativo = lote.getStatus() == StatusLote.ATIVO;
        LocalDate referencia = ativo ? LocalDate.now(clock) : lote.getDataFinalizacao();

        var linhas = CalculoLote.calcular(
                new LoteDados(lote.getDataAlojamento(), lote.getQuantidadeInicial(),
                        standard.getToleranciaPercentual()),
                metricas.findByStandardIdOrderBySemana(standard.getId()).stream()
                        .map(m -> new MetricaDados(m.getSemana(), m.getPesoEsperadoG(), m.getPesoMinG(),
                                m.getPesoMaxG()))
                        .toList(),
                pesagens.findByLoteIdOrderByDataAscIdAsc(loteId).stream()
                        .map(p -> new PesagemDados(p.getData(), p.getPesoMedioG(), p.getTamanhoAmostra()))
                        .toList(),
                mortalidades.findByLoteIdOrderByDataAscIdAsc(loteId).stream()
                        .map(m -> new MortalidadeDados(m.getData(), m.getQuantidade()))
                        .toList(),
                referencia);

        // lote finalizado não tem semana em andamento
        Integer semanaCorrente = ativo ? CalculoLote.semanaDe(lote.getDataAlojamento(), referencia) : null;

        return new RelatorioLoteResponse(lote.getId(), lote.getCodigo(), standard.getId(), standard.getNome(),
                lote.getStatus(), lote.getDataAlojamento(), lote.getDataFinalizacao(), referencia,
                lote.getQuantidadeInicial(),
                linhas.stream()
                        .map(linha -> paraResponse(linha,
                                semanaCorrente != null && linha.semana() == semanaCorrente))
                        .toList());
    }

    private static SemanaRelatorioResponse paraResponse(SemanaRelatorio linha, boolean emAndamento) {
        return new SemanaRelatorioResponse(linha.semana(), linha.pesoRealG(), linha.pesoEsperadoG(),
                linha.pesoMinG(), linha.pesoMaxG(), linha.diferencaG(), linha.diferencaPercentual(),
                linha.status(), linha.avesVivas(), linha.mortalidadeAcumuladaPercentual(), emAndamento);
    }
}
