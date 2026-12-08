package com.pedromolon.granjaapi.mortalidade;

import com.pedromolon.granjaapi.comum.Gravacao;
import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.lote.Lote;
import com.pedromolon.granjaapi.lote.LoteRepository;
import com.pedromolon.granjaapi.lote.StatusLote;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MortalidadeService {

    private static final int MOTIVO_MAXIMO = 160;

    private final MortalidadeRepository mortalidades;
    private final LoteRepository lotes;
    private final MortalidadeMapper mapper;
    private final Clock clock;

    @Transactional
    public MortalidadeResponse criar(Long loteId, MortalidadeRequest request) {
        Lote lote = travarLote(loteId);
        if (lote.getStatus() == StatusLote.FINALIZADO) {
            throw new RegraDeNegocioException("O lote está finalizado e não aceita novos registros de mortalidade");
        }
        var mortalidade = new Mortalidade();
        mortalidade.setLote(lote);
        mortalidade.setData(validarData(request.data(), lote));
        mortalidade.setQuantidade(validarQuantidade(request.quantidade(), lote));
        mortalidade.setMotivo(validarMotivo(request.motivo()));
        return mapper.paraResponse(mortalidades.save(mortalidade));
    }

    @Transactional(readOnly = true)
    public List<MortalidadeResponse> listar(Long loteId) {
        if (!lotes.existsById(loteId)) {
            throw loteNaoEncontrado();
        }
        return mortalidades.findByLoteIdOrderByDataAscIdAsc(loteId).stream().map(mapper::paraResponse).toList();
    }

    @Transactional
    public void excluir(Long loteId, Long mortalidadeId) {
        Lote lote = travarLote(loteId);
        if (lote.getStatus() == StatusLote.FINALIZADO) {
            throw new RegraDeNegocioException(
                    "O lote está finalizado e não permite excluir registros de mortalidade");
        }
        Mortalidade mortalidade = mortalidades.findByIdAndLoteId(mortalidadeId, loteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Registro de mortalidade não encontrado"));
        mortalidades.delete(mortalidade);
    }

    /**
     * Lock pessimista: serializa os lançamentos do lote (o acumulado não estoura) e impede que ele seja
     * finalizado no meio da operação.
     */
    private Lote travarLote(Long loteId) {
        return lotes.buscarParaAtualizar(loteId).orElseThrow(MortalidadeService::loteNaoEncontrado);
    }

    private static RecursoNaoEncontradoException loteNaoEncontrado() {
        return new RecursoNaoEncontradoException("Lote não encontrado");
    }

    private LocalDate validarData(LocalDate data, Lote lote) {
        if (data == null) {
            throw new RegraDeNegocioException("A data da mortalidade é obrigatória");
        }
        if (data.isBefore(lote.getDataAlojamento())) {
            throw new RegraDeNegocioException("A data da mortalidade não pode ser anterior ao alojamento");
        }
        if (data.isAfter(LocalDate.now(clock))) {
            throw new RegraDeNegocioException("A data da mortalidade não pode ser futura");
        }
        return data;
    }

    private int validarQuantidade(Integer quantidade, Lote lote) {
        if (quantidade == null) {
            throw new RegraDeNegocioException("A quantidade de aves mortas é obrigatória");
        }
        if (quantidade < 1) {
            throw new RegraDeNegocioException("A quantidade de aves mortas deve ser maior que zero");
        }
        long acumulado = mortalidades.somarQuantidadePorLote(lote.getId()) + quantidade;
        if (acumulado > lote.getQuantidadeInicial()) {
            throw new RegraDeNegocioException(
                    "A mortalidade acumulada não pode passar da quantidade inicial do lote");
        }
        return quantidade;
    }

    private static String validarMotivo(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            return null;
        }
        String limpo = motivo.strip();
        Gravacao.exigirSemNulo(limpo);
        if (limpo.length() > MOTIVO_MAXIMO) {
            throw new RegraDeNegocioException("O motivo deve ter no máximo " + MOTIVO_MAXIMO + " caracteres");
        }
        return limpo;
    }
}
