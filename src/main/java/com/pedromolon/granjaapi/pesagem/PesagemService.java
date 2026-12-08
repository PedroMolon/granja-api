package com.pedromolon.granjaapi.pesagem;

import com.pedromolon.granjaapi.comum.Gravacao;
import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.lote.Lote;
import com.pedromolon.granjaapi.lote.LoteRepository;
import com.pedromolon.granjaapi.lote.StatusLote;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PesagemService {

    private static final BigDecimal PESO_LIMITE = new BigDecimal("1000000"); // o banco é NUMERIC(8,2)
    private static final int OBSERVACAO_MAXIMA = 500;

    private final PesagemRepository pesagens;
    private final LoteRepository lotes;
    private final PesagemMapper mapper;
    private final Clock clock;

    @Transactional
    public PesagemResponse criar(Long loteId, PesagemRequest request) {
        Lote lote = travarLote(loteId);
        if (lote.getStatus() == StatusLote.FINALIZADO) {
            throw new RegraDeNegocioException("O lote está finalizado e não aceita novas pesagens");
        }
        var pesagem = new Pesagem();
        pesagem.setLote(lote);
        pesagem.setData(validarData(request.data(), lote));
        pesagem.setPesoMedioG(validarPeso(request.pesoMedioG()));
        pesagem.setTamanhoAmostra(validarAmostra(request.tamanhoAmostra(), lote));
        pesagem.setObservacao(validarObservacao(request.observacao()));
        return mapper.paraResponse(pesagens.save(pesagem));
    }

    @Transactional(readOnly = true)
    public List<PesagemResponse> listar(Long loteId) {
        if (!lotes.existsById(loteId)) {
            throw loteNaoEncontrado();
        }
        return pesagens.findByLoteIdOrderByDataAscIdAsc(loteId).stream().map(mapper::paraResponse).toList();
    }

    @Transactional
    public void excluir(Long loteId, Long pesagemId) {
        Lote lote = travarLote(loteId);
        if (lote.getStatus() == StatusLote.FINALIZADO) {
            throw new RegraDeNegocioException("O lote está finalizado e não permite excluir pesagens");
        }
        Pesagem pesagem = pesagens.findByIdAndLoteId(pesagemId, loteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pesagem não encontrada"));
        pesagens.delete(pesagem);
    }

    /** Lock pessimista: impede que o lote seja finalizado enquanto a pesagem é lançada ou excluída. */
    private Lote travarLote(Long loteId) {
        return lotes.buscarParaAtualizar(loteId).orElseThrow(PesagemService::loteNaoEncontrado);
    }

    private static RecursoNaoEncontradoException loteNaoEncontrado() {
        return new RecursoNaoEncontradoException("Lote não encontrado");
    }

    private LocalDate validarData(LocalDate data, Lote lote) {
        if (data == null) {
            throw new RegraDeNegocioException("A data da pesagem é obrigatória");
        }
        if (data.isBefore(lote.getDataAlojamento())) {
            throw new RegraDeNegocioException("A data da pesagem não pode ser anterior ao alojamento");
        }
        if (data.isAfter(LocalDate.now(clock))) {
            throw new RegraDeNegocioException("A data da pesagem não pode ser futura");
        }
        return data;
    }

    private static BigDecimal validarPeso(BigDecimal peso) {
        if (peso == null) {
            throw new RegraDeNegocioException("O peso médio é obrigatório");
        }
        if (peso.signum() <= 0) {
            throw new RegraDeNegocioException("O peso médio deve ser maior que zero");
        }
        if (peso.stripTrailingZeros().scale() > 2) {
            throw new RegraDeNegocioException("O peso médio deve ter no máximo 2 casas decimais");
        }
        if (peso.compareTo(PESO_LIMITE) >= 0) {
            throw new RegraDeNegocioException("O peso médio deve ser menor que 1.000.000 g");
        }
        return peso.setScale(2);
    }

    private static Integer validarAmostra(Integer amostra, Lote lote) {
        if (amostra == null) {
            return null;
        }
        if (amostra < 1) {
            throw new RegraDeNegocioException("O tamanho da amostra deve ser maior que zero");
        }
        if (amostra > lote.getQuantidadeInicial()) {
            throw new RegraDeNegocioException("O tamanho da amostra não pode passar da quantidade inicial do lote");
        }
        return amostra;
    }

    private static String validarObservacao(String observacao) {
        if (observacao == null || observacao.isBlank()) {
            return null;
        }
        String limpa = observacao.strip();
        Gravacao.exigirSemNulo(limpa);
        if (limpa.length() > OBSERVACAO_MAXIMA) {
            throw new RegraDeNegocioException(
                    "A observação deve ter no máximo " + OBSERVACAO_MAXIMA + " caracteres");
        }
        return limpa;
    }
}
