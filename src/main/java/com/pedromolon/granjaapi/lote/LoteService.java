package com.pedromolon.granjaapi.lote;

import com.pedromolon.granjaapi.comum.Gravacao;
import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.mortalidade.MortalidadeRepository;
import com.pedromolon.granjaapi.pesagem.PesagemRepository;
import com.pedromolon.granjaapi.standard.Standard;
import com.pedromolon.granjaapi.standard.StandardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class LoteService {

    private static final String CODIGO_REPETIDO = "Já existe um lote com esse código";
    private static final int CODIGO_MAXIMO = 60;
    private static final int GALPAO_MAXIMO = 60;
    private static final int ORIGEM_MAXIMA = 120;
    private static final Pattern CONTROLE = Pattern.compile("\\p{Cntrl}");

    private final LoteRepository lotes;
    private final StandardRepository standards;
    private final PesagemRepository pesagens;
    private final MortalidadeRepository mortalidades;
    private final LoteMapper mapper;
    private final Clock clock;

    @Transactional
    public LoteResponse criar(LoteRequest request) {
        // a ordem das validações define qual mensagem o usuário vê primeiro
        String codigo = validarCodigo(request.codigo());
        if (lotes.existsByCodigoIgnoreCase(codigo)) {
            throw new RegraDeNegocioException(CODIGO_REPETIDO);
        }
        Standard standard = buscarStandard(request.standardId());
        LocalDate alojamento = validarAlojamento(request.dataAlojamento());
        int quantidade = validarQuantidade(request.quantidadeInicial());

        var lote = new Lote();
        preencher(lote, codigo, standard, alojamento, quantidade, request);
        return mapper.paraResponse(Gravacao.unica("ux_lote_codigo", CODIGO_REPETIDO, () -> lotes.save(lote)));
    }

    /** Correção de cadastro: só em lote ativo, e sem contradizer o que já foi lançado. */
    @Transactional
    public LoteResponse editar(Long id, LoteRequest request) {
        // o lock impede um lançamento entre a conferência dos registros e a gravação
        Lote lote = lotes.buscarParaAtualizar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lote não encontrado"));
        if (lote.getStatus() == StatusLote.FINALIZADO) {
            throw new RegraDeNegocioException("O lote está finalizado e não pode ser alterado");
        }
        String codigo = validarCodigo(request.codigo());
        if (lotes.existsByCodigoIgnoreCaseAndIdNot(codigo, id)) {
            throw new RegraDeNegocioException(CODIGO_REPETIDO);
        }
        Standard standard = buscarStandard(request.standardId());
        LocalDate alojamento = validarAlojamento(request.dataAlojamento());
        int quantidade = validarQuantidade(request.quantidadeInicial());
        if (pesagens.existsByLoteIdAndDataLessThan(id, alojamento)
                || mortalidades.existsByLoteIdAndDataLessThan(id, alojamento)) {
            throw new RegraDeNegocioException("Existem pesagens ou mortalidades anteriores à data de alojamento");
        }
        if (quantidade < mortalidades.somarQuantidadePorLote(id)) {
            throw new RegraDeNegocioException(
                    "A quantidade inicial não pode ser menor que a mortalidade acumulada");
        }
        if (pesagens.existsByLoteIdAndTamanhoAmostraGreaterThan(id, quantidade)) {
            throw new RegraDeNegocioException(
                    "A quantidade inicial não pode ser menor que o tamanho de amostra de uma pesagem");
        }

        preencher(lote, codigo, standard, alojamento, quantidade, request);
        return mapper.paraResponse(
                Gravacao.unica("ux_lote_codigo", CODIGO_REPETIDO, () -> lotes.saveAndFlush(lote)));
    }

    @Transactional
    public LoteResponse finalizar(Long id, LocalDate dataFinalizacao) {
        // o lock segura o lote até o commit: uma segunda finalização espera e já o lê finalizado
        Lote lote = lotes.buscarParaAtualizar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lote não encontrado"));
        if (lote.getStatus() == StatusLote.FINALIZADO) {
            throw new RegraDeNegocioException("O lote já está finalizado");
        }
        LocalDate hoje = LocalDate.now(clock);
        LocalDate data = dataFinalizacao == null ? hoje : dataFinalizacao;
        if (data.isBefore(lote.getDataAlojamento())) {
            throw new RegraDeNegocioException("A data de finalização não pode ser anterior ao alojamento");
        }
        if (data.isAfter(hoje)) {
            throw new RegraDeNegocioException("A data de finalização não pode ser futura");
        }
        if (pesagens.existsByLoteIdAndDataGreaterThan(id, data)
                || mortalidades.existsByLoteIdAndDataGreaterThan(id, data)) {
            throw new RegraDeNegocioException("Existem pesagens ou mortalidades posteriores à data de finalização");
        }
        lote.setStatus(StatusLote.FINALIZADO);
        lote.setDataFinalizacao(data);
        return mapper.paraResponse(lote);
    }

    @Transactional(readOnly = true)
    public List<LoteResponse> listar(StatusLote status) {
        List<Lote> encontrados = status == null
                ? lotes.findAllByOrderByDataAlojamentoDescIdDesc()
                : lotes.findByStatusOrderByDataAlojamentoDescIdDesc(status);
        return encontrados.stream().map(mapper::paraResponse).toList();
    }

    @Transactional(readOnly = true)
    public LoteResponse buscar(Long id) {
        return lotes.findById(id)
                .map(mapper::paraResponse)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lote não encontrado"));
    }

    private static void preencher(Lote lote, String codigo, Standard standard, LocalDate alojamento,
                                  int quantidade, LoteRequest request) {
        lote.setCodigo(codigo);
        lote.setStandard(standard);
        lote.setDataAlojamento(alojamento);
        lote.setQuantidadeInicial(quantidade);
        lote.setGalpao(opcional(request.galpao(), GALPAO_MAXIMO,
                "O galpão deve ter no máximo " + GALPAO_MAXIMO + " caracteres"));
        lote.setOrigem(opcional(request.origem(), ORIGEM_MAXIMA,
                "A origem deve ter no máximo " + ORIGEM_MAXIMA + " caracteres"));
    }

    private static String validarCodigo(String codigo) {
        String limpo = codigo == null ? "" : codigo.strip();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("O código do lote é obrigatório");
        }
        if (limpo.length() > CODIGO_MAXIMO) {
            throw new RegraDeNegocioException("O código do lote deve ter no máximo " + CODIGO_MAXIMO + " caracteres");
        }
        if (CONTROLE.matcher(limpo).find()) {
            throw new RegraDeNegocioException("O código do lote não pode conter quebras de linha nem tabulação");
        }
        return limpo;
    }

    private Standard buscarStandard(Long standardId) {
        if (standardId == null) {
            throw new RegraDeNegocioException("O standard do lote é obrigatório");
        }
        return standards.findById(standardId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Standard não encontrado"));
    }

    private LocalDate validarAlojamento(LocalDate alojamento) {
        if (alojamento == null) {
            throw new RegraDeNegocioException("A data de alojamento é obrigatória");
        }
        if (alojamento.isAfter(LocalDate.now(clock))) {
            throw new RegraDeNegocioException("A data de alojamento não pode ser futura");
        }
        return alojamento;
    }

    private static int validarQuantidade(Integer quantidade) {
        if (quantidade == null) {
            throw new RegraDeNegocioException("A quantidade inicial é obrigatória");
        }
        if (quantidade < 1) {
            throw new RegraDeNegocioException("A quantidade inicial deve ser maior que zero");
        }
        return quantidade;
    }

    private static String opcional(String texto, int maximo, String mensagem) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        Gravacao.exigirSemNulo(limpo);
        if (limpo.length() > maximo) {
            throw new RegraDeNegocioException(mensagem);
        }
        return limpo;
    }
}
